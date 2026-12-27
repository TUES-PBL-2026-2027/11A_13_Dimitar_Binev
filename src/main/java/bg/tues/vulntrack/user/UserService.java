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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final String ENTITY_TYPE = "USER";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher eventPublisher;

    public UserService(
            UserRepository userRepository, PasswordEncoder passwordEncoder, CurrentUser currentUser,
            ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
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

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request) {
        AppUser user = userRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Потребителят не съществува."));
        String fullName = Objects.requireNonNullElse(request.fullName(), user.getFullName());
        Role role = Objects.requireNonNullElse(request.role(), user.getRole());
        boolean active = Objects.requireNonNullElse(request.active(), user.isActive());

        List<String> changes = new ArrayList<>();
        addChange(changes, "име", user.getFullName(), fullName);
        addChange(changes, "роля", user.getRole(), role);
        addChange(changes, "активен", user.isActive() ? "да" : "не", active ? "да" : "не");
        user.update(fullName, role, active);
        if (request.password() != null) {
            Passwords.requireValidLength(request.password());
            user.changePassword(passwordEncoder.encode(request.password()));
            changes.add("нова парола");
        }
        if (!changes.isEmpty()) {
            publish("UPDATE", user, user.getEmail() + ": " + String.join("; ", changes));
        }
        return UserResponse.from(user);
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
