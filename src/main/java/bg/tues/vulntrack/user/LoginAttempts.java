package bg.tues.vulntrack.user;

import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Counts wrong passwords in short transactions around the password check. The check is slow on purpose, and a
 * transaction around it would keep a database connection busy, so a few attackers could stop everybody.
 */
@Component
public class LoginAttempts {

    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public LoginAttempts(UserRepository userRepository, ApplicationEventPublisher eventPublisher, Clock clock) {
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /** An attempt that may go on to the password check. */
    public record Started(Long userId, String passwordHash, boolean lockedAccount) {
    }

    /**
     * Counts the attempt as wrong before the password is checked, and {@link #succeed} takes it back. So with
     * many attempts at the same time only five passwords are checked, and the others are refused here.
     */
    @Transactional(noRollbackFor = AuthenticationException.class)
    public Started start(Long userId) {
        AppUser user = userRepository.findByIdForUpdate(userId).orElseThrow();
        if (user.isLocked(clock.instant())) {
            throw new LockedException("The account is locked");
        }
        if (!user.isActive()) {
            throw new DisabledException("The user is deactivated");
        }
        // The lock has ended: the counting starts over, otherwise one mistake would lock the account again.
        if (user.getLockedUntil() != null) {
            user.resetFailedLogins();
        }
        user.registerFailedLogin(clock.instant());
        return new Started(userId, user.getPasswordHash(), user.isLocked(clock.instant()));
    }

    /** The user may have been deactivated or changed while the password was checked, so this looks again. */
    @Transactional
    public void succeed(Started attempt, AppUserDetails verified) {
        AppUser user = userRepository.findByIdForUpdate(attempt.userId()).orElseThrow();
        if (!user.isActive()) {
            throw new DisabledException("The user was deactivated during the login");
        }
        if (!user.getPasswordHash().equals(attempt.passwordHash()) || user.getRole() != verified.getRole()) {
            throw new BadCredentialsException("The user was changed during the login");
        }
        user.resetFailedLogins();
        eventPublisher.publishEvent(new LoginAttempted(user.getId(), true, user.getEmail()));
    }

    /** Records a refused login. The attempt is null if it was refused before the password check. */
    @Transactional
    public void fail(Long userId, String email, Started attempt) {
        eventPublisher.publishEvent(new LoginAttempted(userId, false, email));
        if (attempt != null && attempt.lockedAccount()) {
            eventPublisher.publishEvent(new AccountLocked(userId, email));
        }
    }
}
