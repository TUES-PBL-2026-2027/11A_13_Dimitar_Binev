package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.NotFoundException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;

    public AuthService(
            AuthenticationManager authenticationManager, UserRepository userRepository, CurrentUser currentUser) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
    }

    /** Checks the email and the password. Throws an AuthenticationException if the login is refused. */
    public Authentication login(String email, String password) {
        return authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, password));
    }

    public UserResponse me() {
        return userRepository.findById(currentUser.id())
                .map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("Потребителят не съществува."));
    }
}
