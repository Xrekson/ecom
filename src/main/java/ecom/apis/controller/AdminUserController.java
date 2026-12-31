package ecom.apis.controller;

import ecom.apis.DTO.ChangeRoleRequest;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.security.CurrentUserService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {
    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;

    public AdminUserController(JdbcTemplate jdbcTemplate, CurrentUserService currentUserService) {
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
    }

    @PatchMapping("/{userId}/role")
    public Map<String, Object> changeRole(
        Authentication authentication,
        @PathVariable long userId,
        @Valid @RequestBody ChangeRoleRequest request
    ) {
        currentUserService.requireRole(authentication, "ADMIN");
        int updated = jdbcTemplate.update(
            """
            UPDATE users
            SET role_id = (SELECT id FROM roles WHERE code = ?), updated_at = CURRENT_TIMESTAMP
            WHERE id = ? AND EXISTS (SELECT 1 FROM roles WHERE code = ?)
            """,
            request.roleCode().toUpperCase(java.util.Locale.ROOT), userId,
            request.roleCode().toUpperCase(java.util.Locale.ROOT));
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
