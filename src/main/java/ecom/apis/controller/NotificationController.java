package ecom.apis.controller;

import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.security.CurrentUserService;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;

    public NotificationController(JdbcTemplate jdbcTemplate, CurrentUserService currentUserService) {
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> list(
        Authentication authentication,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        validatePage(page, size);
        List<Map<String, Object>> items = jdbcTemplate.queryForList(
            """
            SELECT id, type, title, message, payload, read_at, created_at
            FROM notifications WHERE user_id = ?
            ORDER BY created_at DESC, id DESC
            LIMIT ? OFFSET ?
            """,
            currentUserService.id(authentication), size, (long) page * size);
        return Map.of("items", items, "page", page, "size", size);
    }

    @PatchMapping("/{id}/read")
    public Map<String, Object> markRead(Authentication authentication, @PathVariable long id) {
        int updated = jdbcTemplate.update(
            "UPDATE notifications SET read_at = COALESCE(read_at, CURRENT_TIMESTAMP) WHERE id = ? AND user_id = ?",
            id, currentUserService.id(authentication));
        if (updated == 0) {
            throw new ResourceNotFoundException("Notification not found");
        }
        return Map.of("id", id, "read", true);
    }

    @PatchMapping("/read-all")
    public Map<String, Object> markAllRead(Authentication authentication) {
        int updated = jdbcTemplate.update(
            "UPDATE notifications SET read_at = CURRENT_TIMESTAMP WHERE user_id = ? AND read_at IS NULL",
            currentUserService.id(authentication));
        return Map.of("updated", updated);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
    }
}
