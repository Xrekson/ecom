package ecom.apis.service;

import ecom.apis.common.AuctionClosedException;
import ecom.apis.common.AuctionNotFoundException;
import ecom.apis.common.InvalidBidException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BuyNowService {
    private final JdbcTemplate jdbcTemplate;

    private record AuctionState(
        long sellerId,
        BigDecimal buyNowPrice,
        String status,
        OffsetDateTime startTime,
        OffsetDateTime endTime,
        OffsetDateTime databaseTime
    ) {}

    public BuyNowService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Map<String, Object> buyNow(long auctionId, long buyerId) {
        Map<String, Object> existing = jdbcTemplate.query(
            "SELECT * FROM orders WHERE auction_id = ?",
            rs -> rs.next() ? row(rs) : null,
            auctionId);
        if (existing != null) {
            if (((Number) existing.get("buyer_id")).longValue() == buyerId) {
                return existing;
            }
            throw new InvalidBidException("Auction has already been purchased");
        }

        AuctionState auction;
        try {
            auction = jdbcTemplate.queryForObject(
                """
                SELECT seller_id, buy_now_price, status, start_time, end_time, CURRENT_TIMESTAMP AS database_time
                FROM auctions WHERE id = ? FOR UPDATE
                """,
                (rs, rowNum) -> new AuctionState(
                    rs.getLong("seller_id"),
                    rs.getBigDecimal("buy_now_price"),
                    rs.getString("status"),
                    rs.getObject("start_time", OffsetDateTime.class),
                    rs.getObject("end_time", OffsetDateTime.class),
                    rs.getObject("database_time", OffsetDateTime.class)),
                auctionId);
        } catch (EmptyResultDataAccessException exception) {
            throw new AuctionNotFoundException(auctionId);
        }
        Map<String, Object> committedOrder = jdbcTemplate.query(
            "SELECT * FROM orders WHERE auction_id = ?",
            rs -> rs.next() ? row(rs) : null,
            auctionId);
        if (committedOrder != null) {
            if (((Number) committedOrder.get("buyer_id")).longValue() == buyerId) {
                return committedOrder;
            }
            throw new InvalidBidException("Auction has already been purchased");
        }
        if (auction.sellerId() == buyerId) {
            throw new InvalidBidException("Seller cannot buy their own auction");
        }
        if (!"ACTIVE".equals(auction.status())
            || auction.databaseTime().isBefore(auction.startTime())
            || !auction.databaseTime().isBefore(auction.endTime())) {
            throw new AuctionClosedException();
        }
        BigDecimal price = auction.buyNowPrice();
        if (price == null) {
            throw new InvalidBidException("Buy Now is not available for this auction");
        }

        jdbcTemplate.update(
            """
            UPDATE auctions
            SET status = 'ENDED', current_price = ?, highest_bidder_id = ?,
                version = version + 1, updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """,
            price, buyerId, auctionId);
        Long orderId = jdbcTemplate.queryForObject(
            """
            INSERT INTO orders (
                order_number, auction_id, buyer_id, seller_id, subtotal,
                shipping_fee, tax_amount, total_amount, status
            ) VALUES (?, ?, ?, ?, ?, 0, 0, ?, 'PENDING_PAYMENT')
            RETURNING id
            """,
            Long.class,
            "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
            auctionId, buyerId, auction.sellerId(), price, price);
        Long sequence = jdbcTemplate.queryForObject(
            "SELECT COALESCE(MAX(sequence_number), 0) + 1 FROM auction_events WHERE auction_id = ?",
            Long.class,
            auctionId);
        jdbcTemplate.update(
            """
            INSERT INTO auction_events (auction_id, event_type, sequence_number, payload)
            VALUES (?, 'AUCTION_BOUGHT', ?, jsonb_build_object('auctionId', ?, 'buyNow', TRUE, 'finalPrice', ?))
            """,
            auctionId, sequence, auctionId, price);
        jdbcTemplate.update(
            """
            INSERT INTO notifications (user_id, type, title, message, payload)
            VALUES (?, 'AUCTION_WON', 'Auction purchased', 'Your order is ready for checkout',
                    jsonb_build_object('auctionId', ?, 'orderId', ?, 'finalPrice', ?))
            """,
            buyerId, auctionId, orderId, price);
        return jdbcTemplate.queryForMap("SELECT * FROM orders WHERE id = ?", orderId);
    }

    private Map<String, Object> row(java.sql.ResultSet rs) throws java.sql.SQLException {
        return Map.of(
            "id", rs.getLong("id"),
            "buyer_id", rs.getLong("buyer_id"),
            "order_number", rs.getString("order_number"),
            "auction_id", rs.getLong("auction_id"),
            "status", rs.getString("status"),
            "total_amount", rs.getBigDecimal("total_amount"));
    }
}
