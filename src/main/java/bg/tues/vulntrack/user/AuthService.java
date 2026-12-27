package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.NotFoundException;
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

    public AuthService(
            AuthenticationManager authenticationManager, UserRepository userRepository, CurrentUser currentUser,
            ApplicationEventPublisher eventPublisher) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Checks the email and the password. Throws an AuthenticationException if the login is refused.
     * The refusal does not roll back the transaction, otherwise its audit record would be lost.
     */
    @Transactional(noRollbackFor = AuthenticationException.class)
    public Authentication login(String email, String password) {
        Long userId = userRepository.findByEmail(AppUser.normalizeEmail(email)).map(AppUser::getId).orElse(null);
        try {
            Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, password));
            eventPublisher.publishEvent(new LoginAttempted(userId, true, email));
            return authentication;
        } catch (BadCredentialsException | AccountStatusException e) {
            eventPublisher.publishEvent(new LoginAttempted(userId, false, email));
            throw e;
        }
    }

    public UserResponse me() {
        return userRepository.findById(currentUser.id())
                .map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("Потребителят не съществува."));
    }
}
