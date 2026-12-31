package ecom.apis.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuctionClosingService {

    private final JdbcTemplate jdbcTemplate;

    @Transactional
    public int activateScheduledAuctions() {
        return jdbcTemplate.update(
            """
            UPDATE auctions
            SET status = 'ACTIVE',
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP
            WHERE status = 'SCHEDULED'
              AND start_time <= CURRENT_TIMESTAMP
              AND end_time > CURRENT_TIMESTAMP
            """);
    }

    @Transactional
    public int closeExpiredAuctions() {
        List<Long> expiredIds = jdbcTemplate.queryForList(
            """
            SELECT id
            FROM auctions
            WHERE status = 'ACTIVE'
              AND end_time <= CURRENT_TIMESTAMP
            ORDER BY end_time
            LIMIT 100
            FOR UPDATE SKIP LOCKED
            """,
            Long.class
        );

        int closed = 0;
        for (Long auctionId : expiredIds) {
            closed += closeSingleAuction(auctionId);
        }
        return closed;
    }

    private int closeSingleAuction(Long auctionId) {
        var row = jdbcTemplate.queryForMap(
            """
            UPDATE auctions
            SET status = 'ENDED',
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ? AND status = 'ACTIVE'
            RETURNING id, seller_id, highest_bidder_id, current_price, reserve_price
            """,
            auctionId
        );

        Long sellerId = ((Number) row.get("seller_id")).longValue();
        Long winnerId = row.get("highest_bidder_id") == null
            ? null : ((Number) row.get("highest_bidder_id")).longValue();
        BigDecimal currentPrice = (BigDecimal) row.get("current_price");
        BigDecimal reservePrice = (BigDecimal) row.get("reserve_price");

        boolean reserveMet = reservePrice == null || currentPrice.compareTo(reservePrice) >= 0;
        if (winnerId != null && reserveMet) {
            jdbcTemplate.update(
                """
                INSERT INTO orders (
                    order_number, auction_id, buyer_id, seller_id,
                    subtotal, shipping_fee, tax_amount, total_amount, status
                )
                VALUES (?, ?, ?, ?, ?, 0, 0, ?, 'PENDING_PAYMENT')
                ON CONFLICT (auction_id) DO NOTHING
                """,
                "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                auctionId, winnerId, sellerId, currentPrice, currentPrice
            );
            jdbcTemplate.update(
                """
                INSERT INTO notifications (user_id, type, title, message, payload)
                VALUES (?, 'AUCTION_WON', 'You won the auction', 'Your auction order is ready for checkout',
                        jsonb_build_object('auctionId', ?, 'finalPrice', ?))
                """,
                winnerId, auctionId, currentPrice);
        }

        Long nextSeq = nextEventSequence(auctionId);
        String payload = """
            {"auctionId":%d,"hasWinner":%s,"finalPrice":%s,"reserveMet":%s}
            """.formatted(auctionId, winnerId != null && reserveMet, currentPrice, reserveMet);

        jdbcTemplate.update(
            """
            INSERT INTO auction_events (auction_id, event_type, sequence_number, payload)
            VALUES (?, 'AUCTION_ENDED', ?, ?::jsonb)
            """,
            auctionId, nextSeq, payload
        );
        return 1;
    }

    private Long nextEventSequence(Long auctionId) {
        return jdbcTemplate.queryForObject(
            "SELECT COALESCE(MAX(sequence_number), 0) + 1 FROM auction_events WHERE auction_id = ?",
            Long.class,
            auctionId
        );
    }
}
