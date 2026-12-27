package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.ConflictException;
import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.EntityChanged;
import bg.tues.vulntrack.common.NotFoundException;
import bg.tues.vulntrack.common.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final String ENTITY_TYPE = "USER";

    private final UserRepository userRepository;
    private final FindByIndexNameSessionRepository<? extends Session> sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher eventPublisher;

    public UserService(
            UserRepository userRepository, FindByIndexNameSessionRepository<? extends Session> sessionRepository,
            PasswordEncoder passwordEncoder, CurrentUser currentUser, ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
        this.eventPublisher = eventPublisher;
    }

    /** The order is fixed: a client that could sort by any field would learn about the password hashes. */
    @Transactional(readOnly = true)
    public Page<UserResponse> list(Pageable page) {
        Pageable byEmail = PageRequest.of(page.getPageNumber(), page.getPageSize(), Sort.by("email"));
        return userRepository.findAll(byEmail).map(UserResponse::from);
    }

    @Transactional(readOnly = true)
    public List<UserOption> options() {
        return userRepository.findByActiveTrue(Sort.by("fullName", "id")).stream().map(UserOption::from).toList();
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        Passwords.requireValidLength(request.password());
        String email = AppUser.normalizeEmail(request.email());
        if (userRepository.findByEmail(email).isPresent()) {
            throw new ConflictException("Вече има потребител с този имейл.");
        }
        AppUser user = userRepository.save(new AppUser(
                email, request.fullName(), passwordEncoder.encode(request.password()), request.role()));
        publish("CREATE", user, user.getEmail() + ", " + user.getRole());
        return UserResponse.from(user);
    }

    /** A change of role, activity or password also logs the user out everywhere. */
    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request) {
        if (request.password() != null) {
            Passwords.requireValidLength(request.password());
        }
        // Before the row of the user: all transactions must lock in the same order.
        if (mayRemoveAdmin(request)) {
            userRepository.lockActiveAdmins();
        }
        AppUser user = userRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Потребителят не съществува."));
        String fullName = Objects.requireNonNullElse(request.fullName(), user.getFullName());
        Role role = Objects.requireNonNullElse(request.role(), user.getRole());
        boolean active = Objects.requireNonNullElse(request.active(), user.isActive());
        requireAnotherAdmin(user, role, active);

        boolean accessChanged =
                role != user.getRole() || active != user.isActive() || request.password() != null;
        List<String> changes = describeChanges(user, fullName, role, active, request.password() != null);

        user.update(fullName, role, active);
        if (request.password() != null) {
            user.changePassword(passwordEncoder.encode(request.password()));
        }
        if (accessChanged) {
            deleteSessions(user);
        }
        if (!changes.isEmpty()) {
            publish("UPDATE", user, user.getEmail() + ": " + String.join("; ", changes));
        }
        return UserResponse.from(user);
    }

    private static boolean mayRemoveAdmin(UpdateUserRequest request) {
        return Boolean.FALSE.equals(request.active()) || request.role() != null && request.role() != Role.ADMIN;
    }

    /** Without an active ADMIN nobody could manage users any more. */
    private void requireAnotherAdmin(AppUser user, Role newRole, boolean newActive) {
        boolean isActiveAdmin = user.getRole() == Role.ADMIN && user.isActive();
        boolean staysActiveAdmin = newRole == Role.ADMIN && newActive;
        if (isActiveAdmin && !staysActiveAdmin && userRepository.countByRoleAndActiveTrue(Role.ADMIN) == 1) {
            throw new ConflictException("Последният активен ADMIN не може да бъде деактивиран или понижен.");
        }
    }

    /** The role is kept in the session, so an old session would keep the old rights. */
    private void deleteSessions(AppUser user) {
        sessionRepository.findByPrincipalName(user.getEmail()).keySet().forEach(sessionRepository::deleteById);
    }

    private static List<String> describeChanges(
            AppUser user, String fullName, Role role, boolean active, boolean newPassword) {
        List<String> changes = new ArrayList<>();
        addChange(changes, "име", user.getFullName(), fullName);
        addChange(changes, "роля", user.getRole(), role);
        addChange(changes, "активен", user.isActive() ? "да" : "не", active ? "да" : "не");
        if (newPassword) {
            changes.add("нова парола");
        }
        return changes;
    }

    private static void addChange(List<String> changes, String name, Object before, Object after) {
        if (!before.equals(after)) {
            changes.add(name + ": " + before + " → " + after);
        }
    }

    private void publish(String action, AppUser user, String details) {
        eventPublisher.publishEvent(new EntityChanged(currentUser.id(), action, ENTITY_TYPE, user.getId(), details));
    }
}
