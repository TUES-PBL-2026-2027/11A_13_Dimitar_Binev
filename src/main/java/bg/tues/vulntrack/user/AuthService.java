package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.NotFoundException;
import java.time.Clock;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public AuthService(
            AuthenticationManager authenticationManager, UserRepository userRepository, CurrentUser currentUser,
            ApplicationEventPublisher eventPublisher, Clock clock) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * Checks the email and the password. Throws an AuthenticationException if the login is refused.
     * The refusal does not roll back the transaction, otherwise the count of wrong passwords and the
     * audit record would be lost.
     */
    @Transactional(noRollbackFor = AuthenticationException.class)
    public Authentication login(String email, String password) {
        Optional<AppUser> user = userRepository.findByEmailForUpdate(AppUser.normalizeEmail(email));
        user.ifPresent(this::resetExpiredLock);
        Long userId = user.map(AppUser::getId).orElse(null);
        try {
            Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, password));
            user.ifPresent(AppUser::resetFailedLogins);
            eventPublisher.publishEvent(new LoginAttempted(userId, true, email));
            return authentication;
        } catch (BadCredentialsException e) {
            user.ifPresent(found -> found.registerFailedLogin(clock.instant()));
            eventPublisher.publishEvent(new LoginAttempted(userId, false, email));
            throw e;
        } catch (AccountStatusException e) {
            eventPublisher.publishEvent(new LoginAttempted(userId, false, email));
            throw e;
        }
    }

    /** After the 15 minutes the counting starts over; otherwise one more mistake would lock the account again. */
    private void resetExpiredLock(AppUser user) {
        if (user.getLockedUntil() != null && !user.isLocked(clock.instant())) {
            user.resetFailedLogins();
        }
    }

    public UserResponse me() {
        return userRepository.findById(currentUser.id())
                .map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("Потребителят не съществува."));
    }
}
