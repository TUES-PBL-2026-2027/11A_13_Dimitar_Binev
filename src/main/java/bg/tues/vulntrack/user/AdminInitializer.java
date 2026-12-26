package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first ADMIN at startup. Only an ADMIN can create users, so without it nobody could log in. */
@Component
@EnableConfigurationProperties(AdminProperties.class)
public class AdminInitializer implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(AdminInitializer.class);

    private final AdminProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminInitializer(
            AdminProperties properties, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = AppUser.normalizeEmail(properties.email());
        if (userRepository.findByEmail(email).isPresent()) {
            return;
        }
        String passwordHash = passwordEncoder.encode(properties.password());
        AppUser admin = new AppUser(email, "Администратор", passwordHash, Role.ADMIN);
        if (userRepository.insertIfAbsent(admin) == 1) {
            LOG.info("Created the first ADMIN");
        }
    }
}
