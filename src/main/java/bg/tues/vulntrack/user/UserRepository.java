package bg.tues.vulntrack.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    /** The email must be in lower case, see {@link AppUser#normalizeEmail}. */
    Optional<AppUser> findByEmail(String email);

    /**
     * Adds the user unless the email is taken, and returns the number of added rows.
     * Safe when two copies of the application start at the same time.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO app_user (email, full_name, password_hash, role, created_at, updated_at)
            VALUES (:#{#admin.email}, :#{#admin.fullName}, :#{#admin.passwordHash}, :#{#admin.role.name()},
                    now(), now())
            ON CONFLICT (email) DO NOTHING""")
    int insertIfAbsent(AppUser admin);
}
