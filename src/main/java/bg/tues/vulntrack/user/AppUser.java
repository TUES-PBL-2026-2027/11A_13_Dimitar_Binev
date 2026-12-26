package bg.tues.vulntrack.user;

import bg.tues.vulntrack.common.BaseEntity;
import bg.tues.vulntrack.common.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.Locale;

/** A user of the system. Users are never deleted, only deactivated. */
@Entity
public class AppUser extends BaseEntity {

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private int failedLoginAttempts;

    private Instant lockedUntil;

    /** For Hibernate only. */
    protected AppUser() {
    }

    public AppUser(String email, String fullName, String passwordHash, Role role) {
        this.email = normalizeEmail(email);
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    /** Emails are stored in lower case, so that they are unique regardless of case. */
    public static String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public int getFailedLoginAttempts() {
        return failedLoginAttempts;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }
}
