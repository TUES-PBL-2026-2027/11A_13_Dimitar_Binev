package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.Role;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    /** The email must be in lower case, see {@link AppUser#normalizeEmail}. */
    Optional<AppUser> findByEmail(String email);

    /**
     * Same as {@link #findByEmail}, but other transactions wait for the row until this one ends. Without it,
     * wrong passwords sent at the same time would all be checked before any of them is counted.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM AppUser u WHERE u.email = :email")
    Optional<AppUser> findByEmailForUpdate(String email);

    /** Locks the row, so that two changes at the same time do not overwrite each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM AppUser u WHERE u.id = :id")
    Optional<AppUser> findByIdForUpdate(Long id);

    /**
     * Locks every active ADMIN, always in the same order, so that two transactions cannot block each other.
     * A second transaction waits here and then sees what the first one changed.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM AppUser u WHERE u.role = ADMIN AND u.active = true ORDER BY u.id")
    List<AppUser> lockActiveAdmins();

    long countByRoleAndActiveTrue(Role role);

    List<AppUser> findByActiveTrue(Sort sort);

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
