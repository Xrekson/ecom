package ecom.apis.service;

import ecom.apis.common.ResourceNotFoundException;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WatchlistService {
    private final JdbcTemplate jdbcTemplate;

    public WatchlistService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Object> list(long userId, int page, int size) {
        validatePage(page, size);
        List<Map<String, Object>> items = jdbcTemplate.queryForList(
            """
            SELECT a.id AS auction_id, a.current_price, a.end_time, a.status,
                   p.title, p.slug, w.created_at AS added_at
            FROM auction_watchlists w
            JOIN auctions a ON a.id = w.auction_id
            JOIN products p ON p.id = a.product_id
            WHERE w.user_id = ?
            ORDER BY w.created_at DESC
            LIMIT ? OFFSET ?
            """,
            userId, size, (long) page * size);
        return Map.of("items", items, "page", page, "size", size);
    }

    @Transactional
    public Map<String, Object> add(long userId, long auctionId) {
        Boolean exists = jdbcTemplate.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM auctions WHERE id = ?)",
            Boolean.class,
            auctionId);
        if (!Boolean.TRUE.equals(exists)) {
            throw new ResourceNotFoundException("Auction not found");
        }
        jdbcTemplate.update(
            """
            INSERT INTO auction_watchlists (auction_id, user_id)
            VALUES (?, ?)
            ON CONFLICT (auction_id, user_id) DO NOTHING
            """,
            auctionId, userId);
        return Map.of("auctionId", auctionId, "watching", true);
    }

    public void remove(long userId, long auctionId) {
        jdbcTemplate.update(
            "DELETE FROM auction_watchlists WHERE auction_id = ? AND user_id = ?",
            auctionId, userId);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
    }
}
