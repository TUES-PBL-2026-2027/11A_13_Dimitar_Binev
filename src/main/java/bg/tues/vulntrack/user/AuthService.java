package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.NotFoundException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final LoginAttempts loginAttempts;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;

    public AuthService(
            AuthenticationManager authenticationManager, LoginAttempts loginAttempts, UserRepository userRepository,
            CurrentUser currentUser) {
        this.authenticationManager = authenticationManager;
        this.loginAttempts = loginAttempts;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
    }

    /**
     * Checks the email and the password. Throws an AuthenticationException if the login is refused.
     * Deliberately without a transaction, see {@link LoginAttempts}.
     */
    public Authentication login(String email, String password) {
        Long userId = userRepository.findByEmail(AppUser.normalizeEmail(email)).map(AppUser::getId).orElse(null);
        LoginAttempts.Started attempt = null;
        try {
            if (userId != null) {
                attempt = loginAttempts.start(userId);
            }
            // For an unknown email Spring Security also takes the time of a check and then refuses.
            Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, password));
            if (attempt == null) {
                throw new BadCredentialsException("The user was created during the login");
            }
            loginAttempts.succeed(attempt, (AppUserDetails) authentication.getPrincipal());
            return authentication;
        } catch (BadCredentialsException | AccountStatusException e) {
            loginAttempts.fail(userId, email, attempt);
            throw e;
        }
    }

    public UserResponse me() {
        return userRepository.findById(currentUser.id())
                .map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("Потребителят не съществува."));
    }
}
