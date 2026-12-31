package ecom.apis.controller;

import ecom.apis.DTO.AuctionRequest;
import ecom.apis.common.AuctionNotFoundException;
import ecom.apis.common.AuctionStatus;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.security.CurrentUserService;
import ecom.apis.service.BuyNowService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auctions")
public class AuctionController {
    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;
    private final BuyNowService buyNowService;

    public AuctionController(
        JdbcTemplate jdbcTemplate,
        CurrentUserService currentUserService,
        BuyNowService buyNowService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
        this.buyNowService = buyNowService;
    }

    @GetMapping
    public Map<String, Object> list(
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        validatePage(page, size);
        AuctionStatus auctionStatus = status == null ? null
            : AuctionStatus.valueOf(status.toUpperCase(java.util.Locale.ROOT));
        List<Map<String, Object>> auctions = auctionStatus == null
            ? jdbcTemplate.queryForList(
                """
                SELECT a.id, a.product_id, a.starting_price, a.current_price,
                       a.minimum_increment, a.buy_now_price, a.total_bids,
                       a.start_time, a.end_time, a.status, a.created_at, a.updated_at,
                       p.title, p.slug, p.brand, p.model
                FROM auctions a JOIN products p ON p.id = a.product_id
                WHERE p.status = 'PUBLISHED'
                ORDER BY a.end_time ASC, a.id ASC
                LIMIT ? OFFSET ?
                """,
                size, (long) page * size)
            : jdbcTemplate.queryForList(
                """
                SELECT a.id, a.product_id, a.starting_price, a.current_price,
                       a.minimum_increment, a.buy_now_price, a.total_bids,
                       a.start_time, a.end_time, a.status, a.created_at, a.updated_at,
                       p.title, p.slug, p.brand, p.model
                FROM auctions a JOIN products p ON p.id = a.product_id
                WHERE p.status = 'PUBLISHED' AND a.status = ?
                ORDER BY a.end_time ASC, a.id ASC
                LIMIT ? OFFSET ?
                """,
                auctionStatus.name(), size, (long) page * size);
        return Map.of("items", auctions, "page", page, "size", size);
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(@PathVariable long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
            """
            SELECT a.id, a.product_id, a.starting_price, a.current_price,
                   a.minimum_increment, a.buy_now_price, a.total_bids,
                   a.start_time, a.end_time, a.status, a.created_at, a.updated_at,
                   p.title, p.slug, p.description AS product_description, p.condition, p.brand, p.model
            FROM auctions a JOIN products p ON p.id = a.product_id
            WHERE a.id = ? AND p.status = 'PUBLISHED'
            """,
            id);
        if (rows.isEmpty()) {
            throw new AuctionNotFoundException(id);
        }
        return rows.getFirst();
    }

    @PostMapping
    @Transactional
    public Map<String, Object> create(Authentication authentication, @Valid @RequestBody AuctionRequest request) {
        currentUserService.requireRole(authentication, "SELLER");
        long sellerId = currentUserService.id(authentication);
        if (!request.endTime().isAfter(request.startTime())) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
        if (request.endTime().isBefore(java.time.OffsetDateTime.now())) {
            throw new IllegalArgumentException("endTime must be in the future");
        }
        if (request.reservePrice() != null
            && request.reservePrice().compareTo(request.startingPrice()) < 0) {
            throw new IllegalArgumentException("reservePrice must be at least startingPrice");
        }
        if (request.buyNowPrice() != null
            && request.buyNowPrice().compareTo(request.startingPrice()) < 0) {
            throw new IllegalArgumentException("buyNowPrice must be at least startingPrice");
        }
        Long ownedProduct = jdbcTemplate.query(
            """
            SELECT id FROM products
            WHERE id = ? AND seller_id = ? AND status = 'PUBLISHED'
            FOR UPDATE
            """,
            rs -> rs.next() ? rs.getLong(1) : null,
            request.productId(), sellerId);
        if (ownedProduct == null) {
            throw new ResourceNotFoundException("Published product not found for this seller");
        }

        Long id = jdbcTemplate.queryForObject(
            """
            INSERT INTO auctions (
                product_id, seller_id, starting_price, current_price, minimum_increment,
                reserve_price, buy_now_price, start_time, end_time, status
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, CASE
                WHEN ? <= CURRENT_TIMESTAMP THEN 'ACTIVE' ELSE 'SCHEDULED' END)
            RETURNING id
            """,
            Long.class,
            request.productId(), sellerId, request.startingPrice(), request.startingPrice(),
            request.minimumIncrement(), request.reservePrice(), request.buyNowPrice(),
            request.startTime(), request.endTime(), request.startTime());
        return jdbcTemplate.queryForMap("SELECT * FROM auctions WHERE id = ?", id);
    }

    @PostMapping("/{id}/buy-now")
    public Map<String, Object> buyNow(Authentication authentication, @PathVariable long id) {
        return buyNowService.buyNow(id, currentUserService.id(authentication));
    }

    @PostMapping("/{id}/cancel")
    @Transactional
    public Map<String, Object> cancel(Authentication authentication, @PathVariable long id) {
        currentUserService.requireRole(authentication, "SELLER");
        long sellerId = currentUserService.id(authentication);
        Map<String, Object> auction = jdbcTemplate.query(
            "SELECT status, total_bids FROM auctions WHERE id = ? AND seller_id = ? FOR UPDATE",
            rs -> rs.next() ? Map.of("status", rs.getString("status"), "totalBids", rs.getInt("total_bids")) : null,
            id, sellerId);
        if (auction == null) {
            throw new AuctionNotFoundException(id);
        }
        if (!List.of("SCHEDULED", "ACTIVE").contains(auction.get("status"))
            || ((Number) auction.get("totalBids")).intValue() != 0) {
            throw new IllegalArgumentException("Only a scheduled or active auction with no bids can be cancelled");
        }
        jdbcTemplate.update(
            """
            UPDATE auctions SET status = 'CANCELLED', version = version + 1,
                updated_at = CURRENT_TIMESTAMP WHERE id = ?
            """,
            id);
        Long sequence = jdbcTemplate.queryForObject(
            "SELECT COALESCE(MAX(sequence_number), 0) + 1 FROM auction_events WHERE auction_id = ?",
            Long.class,
            id);
        jdbcTemplate.update(
            """
            INSERT INTO auction_events (auction_id, event_type, sequence_number, payload)
            VALUES (?, 'AUCTION_CANCELLED', ?, jsonb_build_object('auctionId', ?))
            """,
            id, sequence, id);
        return jdbcTemplate.queryForMap("SELECT id, status, updated_at FROM auctions WHERE id = ?", id);
    }

    @GetMapping("/{id}/bids")
    public Map<String, Object> bids(
        @PathVariable long id,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        validatePage(page, size);
        Boolean exists = jdbcTemplate.queryForObject(
            """
            SELECT EXISTS (
                SELECT 1 FROM auctions a JOIN products p ON p.id = a.product_id
                WHERE a.id = ? AND p.status = 'PUBLISHED'
            )
            """,
            Boolean.class,
            id);
        if (!Boolean.TRUE.equals(exists)) {
            throw new AuctionNotFoundException(id);
        }
        List<?> items = jdbcTemplate.queryForList(
            """
            SELECT id, amount, created_at,
                   'Bidder ' || ROW_NUMBER() OVER (ORDER BY created_at, id) AS bidder_label
            FROM bids
            WHERE auction_id = ?
            ORDER BY created_at DESC, id DESC
            LIMIT ? OFFSET ?
            """,
            id, size, (long) page * size);
        return Map.of("items", items, "page", page, "size", size);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
    }
}
