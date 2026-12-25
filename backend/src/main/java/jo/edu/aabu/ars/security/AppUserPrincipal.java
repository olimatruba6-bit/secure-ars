package jo.edu.aabu.ars.security;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** The authenticated user held in the server-side session. The role comes from the database, never from the client. */
public class AppUserPrincipal implements UserDetails, CredentialsContainer {
    private final long userId;
    private final String username;
    private String passwordHash;
    private final String role;
    private final boolean active;
    private final int failedAttempts;
    private final LocalDateTime lockedUntil;
    private final Long studentId;
    private final Long lecturerId;

    public AppUserPrincipal(long userId, String username, String passwordHash, String role, boolean active,
                            int failedAttempts, LocalDateTime lockedUntil, Long studentId, Long lecturerId) {
        this.userId = userId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.active = active;
        this.failedAttempts = failedAttempts;
        this.lockedUntil = lockedUntil;
        this.studentId = studentId;
        this.lecturerId = lecturerId;
    }

    public long getUserId() { return userId; }
    public String getRole() { return role; }
    public int getFailedAttempts() { return failedAttempts; }
    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public Long getStudentId() { return studentId; }
    public Long getLecturerId() { return lecturerId; }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }
    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return username; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() {
        return lockedUntil == null || !lockedUntil.isAfter(LocalDateTime.now());
    }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return active; }
    @Override public void eraseCredentials() { this.passwordHash = null; }
}
