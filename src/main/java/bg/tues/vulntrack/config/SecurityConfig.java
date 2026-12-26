package bg.tues.vulntrack.config;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;

import bg.tues.vulntrack.common.Role;
import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;

/** Who may call which address. Rules about a single object, such as "own task", are in the services. */
@Configuration
public class SecurityConfig {

    private static final String API = "/api/v1";
    private static final String ADMIN = Role.ADMIN.name();
    private static final String ANALYST = Role.ANALYST.name();
    private static final String ENGINEER = Role.ENGINEER.name();

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http, SecurityErrorWriter errorWriter, CsrfTokenRepository csrfTokenRepository) {
        return http
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(GET, "/actuator/health", "/actuator/health/*").permitAll()
                        .requestMatchers(GET, API + "/auth/csrf").permitAll()
                        .requestMatchers(POST, API + "/auth/login").permitAll()
                        .requestMatchers(API + "/auth/me", API + "/auth/logout").authenticated()
                        .requestMatchers(API + "/users/options").hasRole(ANALYST)
                        .requestMatchers(API + "/users/**").hasRole(ADMIN)
                        .requestMatchers(API + "/assets/**").hasRole(ANALYST)
                        .requestMatchers(API + "/vulnerabilities/**").hasRole(ANALYST)
                        .requestMatchers(API + "/findings/**").hasRole(ANALYST)
                        .requestMatchers(API + "/tasks").hasRole(ANALYST)
                        .requestMatchers(API + "/tasks/mine").hasRole(ENGINEER)
                        .requestMatchers(API + "/tasks/**").authenticated()
                        .requestMatchers(API + "/reports/**", API + "/audit-log/**").hasRole(ADMIN)
                        // A new address stays closed until a rule for it is added above.
                        .anyRequest().denyAll())
                // The token travels in a cookie that the page reads and sends back in the header X-XSRF-TOKEN.
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(errorWriter)
                        .accessDeniedHandler(errorWriter))
                // Otherwise every request without login would leave a session in the database.
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(logout -> logout
                        .logoutUrl(API + "/auth/logout")
                        .logoutSuccessHandler((request, response, authentication) -> {
                            if (authentication == null) {
                                errorWriter.writeUnauthorized(response);
                            } else {
                                response.setStatus(HttpStatus.NO_CONTENT.value());
                            }
                        }))
                .build();
    }

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        return CookieCsrfTokenRepository.withHttpOnlyFalse();
    }

    /** After login the session id and the CSRF token are new, so values known before it are useless. */
    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokenRepository) {
        SessionAuthenticationStrategy newCsrfToken = (authentication, request, response) ->
                csrfTokenRepository.saveToken(csrfTokenRepository.generateToken(request), request, response);
        return new CompositeSessionAuthenticationStrategy(
                List.of(new ChangeSessionIdAuthenticationStrategy(), newCsrfToken));
    }

    /** Checks the password of a login with the user details service and the password encoder. */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) {
        return configuration.getAuthenticationManager();
    }

    /** ADMIN may do everything ANALYST may. ENGINEER is separate. */
    @Bean
    public RoleHierarchy roleHierarchy() {
        return RoleHierarchyImpl.withDefaultRolePrefix().role(ADMIN).implies(ANALYST).build();
    }

    /** Hashes with bcrypt and puts the algorithm in front of the hash: {bcrypt}$2a$10$... */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
