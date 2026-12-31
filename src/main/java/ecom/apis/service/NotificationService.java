package ecom.apis.service;

import ecom.apis.common.ResourceNotFoundException;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {
    private final JdbcTemplate jdbcTemplate;

    public NotificationService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Object> list(long userId, int page, int size) {
        validatePage(page, size);
        List<Map<String, Object>> items = jdbcTemplate.queryForList(
            """
            SELECT id, type, title, message, payload, read_at, created_at
            FROM notifications WHERE user_id = ?
            ORDER BY created_at DESC, id DESC
            LIMIT ? OFFSET ?
            """,
            userId, size, (long) page * size);
        return Map.of("items", items, "page", page, "size", size);
    }

    public Map<String, Object> markRead(long userId, long id) {
        int updated = jdbcTemplate.update(
            "UPDATE notifications SET read_at = COALESCE(read_at, CURRENT_TIMESTAMP) WHERE id = ? AND user_id = ?",
            id, userId);
        if (updated == 0) {
            throw new ResourceNotFoundException("Notification not found");
        }
        return Map.of("id", id, "read", true);
    }

    public Map<String, Object> markAllRead(long userId) {
        int updated = jdbcTemplate.update(
            "UPDATE notifications SET read_at = CURRENT_TIMESTAMP WHERE user_id = ? AND read_at IS NULL",
            userId);
        return Map.of("updated", updated);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
    }
}
