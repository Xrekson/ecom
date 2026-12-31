package ecom.apis.service;

import ecom.apis.common.ResourceNotFoundException;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AdminUserService {
    private final JdbcTemplate jdbcTemplate;

    public AdminUserService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Object> changeRole(long userId, String roleCode) {
        String normalizedRole = roleCode.toUpperCase(Locale.ROOT);
        int updated = jdbcTemplate.update(
            """
            UPDATE users
            SET role_id = (SELECT id FROM roles WHERE code = ?), updated_at = CURRENT_TIMESTAMP
            WHERE id = ? AND EXISTS (SELECT 1 FROM roles WHERE code = ?)
            """,
            normalizedRole, userId, normalizedRole);
        if (updated == 0) {
            throw new ResourceNotFoundException("User or role not found");
        }
        return jdbcTemplate.queryForMap(
            """
            SELECT u.id, u.username, u.email, r.code AS role, u.status, u.updated_at
            FROM users u JOIN roles r ON r.id = u.role_id
            WHERE u.id = ?
            """,
            userId);
    }
}
