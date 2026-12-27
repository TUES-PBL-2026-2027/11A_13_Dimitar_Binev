package bg.tues.vulntrack.user;

import java.time.Clock;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Finds the user by email when Spring Security checks a login. */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final Clock clock;

    public AppUserDetailsService(UserRepository userRepository, Clock clock) {
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return userRepository.findByEmail(AppUser.normalizeEmail(email))
                .map(user -> new AppUserDetails(user, clock.instant()))
                .orElseThrow(() -> new UsernameNotFoundException("No user with this email"));
    }
}
