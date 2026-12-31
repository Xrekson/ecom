package ecom.apis.controller;

import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.security.CurrentUserService;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class WatchlistController {
    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;

    public WatchlistController(JdbcTemplate jdbcTemplate, CurrentUserService currentUserService) {
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/users/me/watchlist")
    public Map<String, Object> list(
        Authentication authentication,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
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
            currentUserService.id(authentication), size, (long) page * size);
        return Map.of("items", items, "page", page, "size", size);
    }

    @PostMapping("/auctions/{auctionId}/watchlist")
    @Transactional
    public Map<String, Object> add(Authentication authentication, @PathVariable long auctionId) {
        long userId = currentUserService.id(authentication);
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

    @DeleteMapping("/auctions/{auctionId}/watchlist")
    public void remove(Authentication authentication, @PathVariable long auctionId) {
        jdbcTemplate.update(
            "DELETE FROM auction_watchlists WHERE auction_id = ? AND user_id = ?",
            auctionId, currentUserService.id(authentication));
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
    }
}
