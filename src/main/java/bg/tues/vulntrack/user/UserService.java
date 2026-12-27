package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.ChangeList;
import bg.tues.vulntrack.common.ConflictException;
import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.EntityChanged;
import bg.tues.vulntrack.common.NotFoundException;
import bg.tues.vulntrack.common.Pages;
import bg.tues.vulntrack.common.Role;
import java.util.List;
import java.util.Objects;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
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
    private final AssignedWork assignedWork;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher eventPublisher;

    public UserService(
            UserRepository userRepository, FindByIndexNameSessionRepository<? extends Session> sessionRepository,
            AssignedWork assignedWork, PasswordEncoder passwordEncoder, CurrentUser currentUser,
            ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.assignedWork = assignedWork;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> list(Pageable page) {
        return userRepository.findAll(Pages.sorted(page, Sort.by("email"))).map(UserResponse::from);
    }

    @Transactional(readOnly = true)
    public List<UserOption> options() {
        return userRepository.findByActiveTrue(Sort.by("fullName", "id")).stream().map(UserOption::from).toList();
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        Passwords.requireValidLength(request.password());
        if (userRepository.findByEmail(request.email()).isPresent()) {
            throw new ConflictException("Вече има потребител с този имейл.");
        }
        AppUser user = userRepository.save(new AppUser(
                request.email(), request.fullName(), passwordEncoder.encode(request.password()), request.role()));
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
        requireNoUnfinishedWork(user, role, active);

        boolean accessChanged =
                role != user.getRole() || active != user.isActive() || request.password() != null;
        ChangeList changes = compare(user, fullName, role, active, request.password() != null);

        user.update(fullName, role, active);
        if (request.password() != null) {
            user.changePassword(passwordEncoder.encode(request.password()));
        }
        if (accessChanged) {
            deleteSessions(user);
        }
        if (!changes.isEmpty()) {
            publish("UPDATE", user, user.getEmail() + ": " + changes);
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

    /** Only an active ENGINEER can move a task on, so the tasks of anybody else would be stuck. */
    private void requireNoUnfinishedWork(AppUser user, Role newRole, boolean newActive) {
        boolean isActiveEngineer = user.getRole() == Role.ENGINEER && user.isActive();
        boolean staysActiveEngineer = newRole == Role.ENGINEER && newActive;
        if (isActiveEngineer && !staysActiveEngineer && assignedWork.hasUnfinished(user.getId())) {
            throw new ConflictException("Потребителят има незавършени задачи. Първо ги приключете, а после го "
                    + "деактивирайте или сменете ролята му.");
        }
    }

    /** The role is kept in the session, so an old session would keep the old rights. */
    private void deleteSessions(AppUser user) {
        sessionRepository.findByPrincipalName(user.getEmail()).keySet().forEach(sessionRepository::deleteById);
    }

    private static ChangeList compare(
            AppUser user, String fullName, Role role, boolean active, boolean newPassword) {
        ChangeList changes = new ChangeList();
        changes.compare("име", user.getFullName(), fullName);
        changes.compare("роля", user.getRole(), role);
        changes.compare("активен", user.isActive(), active);
        if (newPassword) {
            changes.add("нова парола");
        }
        return changes;
    }

    private void publish(String action, AppUser user, String details) {
        eventPublisher.publishEvent(new EntityChanged(currentUser.id(), action, ENTITY_TYPE, user.getId(), details));
    }
}
