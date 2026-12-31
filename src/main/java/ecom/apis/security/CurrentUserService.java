package ecom.apis.security;

import ecom.apis.common.ResourceNotFoundException;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {
    private final JdbcTemplate jdbcTemplate;

    public CurrentUserService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long id(Authentication authentication) {
        Long id = jdbcTemplate.query(
            "SELECT id FROM users WHERE username = ? AND status = 'ACTIVE'",
            rs -> rs.next() ? rs.getLong(1) : null,
            authentication.getName());
        if (id == null) {
            throw new ResourceNotFoundException("Authenticated user no longer exists");
        }
        return id;
    }

    public boolean hasRole(Authentication authentication, String roleCode) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
            """
            SELECT EXISTS (
                SELECT 1 FROM users u JOIN roles r ON r.id = u.role_id
                WHERE u.username = ? AND r.code = ?
            )
            """,
            Boolean.class,
            authentication.getName(),
            roleCode));
    }

    public void requireRole(Authentication authentication, String roleCode) {
        if (!hasRole(authentication, roleCode) && !hasRole(authentication, "ADMIN")) {
            throw new org.springframework.security.access.AccessDeniedException(
                "This operation requires the " + roleCode + " role");
        }
    }
}
