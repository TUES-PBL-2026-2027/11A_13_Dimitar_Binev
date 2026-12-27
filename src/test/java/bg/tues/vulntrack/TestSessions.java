package bg.tues.vulntrack;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;

/** Saves a logged-in session directly, without a login that would stay in the audit log. */
public final class TestSessions {

    private TestSessions() {
    }

    public static <S extends Session> Cookie save(
            FindByIndexNameSessionRepository<S> repository, UserDetails user, Instant lastUsed) {
        S session = repository.createSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(
                        user, null, user.getAuthorities())));
        session.setLastAccessedTime(lastUsed);
        repository.save(session);
        return new Cookie("SESSION",
                Base64.getEncoder().encodeToString(session.getId().getBytes(StandardCharsets.UTF_8)));
    }
}
