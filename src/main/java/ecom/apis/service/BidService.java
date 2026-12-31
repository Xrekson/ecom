package ecom.apis.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ecom.apis.DTO.BidResult;
import ecom.apis.common.AuctionClosedException;
import ecom.apis.common.AuctionNotFoundException;
import ecom.apis.common.InvalidBidException;
import org.springframework.dao.EmptyResultDataAccessException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BidService {

    private final JdbcTemplate jdbcTemplate;

    private record AuctionLock(
        Long id, Long sellerId, Long highestBidderId, BigDecimal currentPrice, BigDecimal minimumIncrement,
        String status, OffsetDateTime startTime, OffsetDateTime endTime
    ) {}

    @Transactional
    public BidResult placeBid(Long auctionId, Long bidderId, BigDecimal amount, UUID requestId) {
        if (amount == null || requestId == null) {
            throw new InvalidBidException("Bid amount and request ID are required");
        }
        AuctionLock auction;
        try {
            auction = jdbcTemplate.queryForObject(
            """
            SELECT id, seller_id, highest_bidder_id, current_price, minimum_increment,
                   status, start_time, end_time
            FROM auctions
            WHERE id = ?
            FOR UPDATE
            """,
            (rs, rowNum) -> new AuctionLock(
                rs.getLong("id"),
                rs.getLong("seller_id"),
                rs.getObject("highest_bidder_id", Long.class),
                rs.getBigDecimal("current_price"),
                rs.getBigDecimal("minimum_increment"),
                rs.getString("status"),
                rs.getObject("start_time", OffsetDateTime.class),
                rs.getObject("end_time", OffsetDateTime.class)
            ),
            auctionId
            );
        } catch (EmptyResultDataAccessException exception) {
            throw new AuctionNotFoundException(auctionId);
        }

        java.util.List<BidResult> existingBids = jdbcTemplate.query(
            "SELECT id, auction_id, bidder_id, amount FROM bids WHERE request_id = ?",
            (rs, rowNum) -> new BidResult(
                rs.getLong("id"), rs.getLong("auction_id"),
                rs.getLong("bidder_id"), rs.getBigDecimal("amount"), "ACCEPTED"
            ),
            requestId
        );
        if (!existingBids.isEmpty()) {
            BidResult prev = existingBids.getFirst();
            if (!prev.getAuctionId().equals(auctionId) || !prev.getBidderId().equals(bidderId)
                || prev.getAmount().compareTo(amount) != 0) {
                throw new InvalidBidException("Request ID already used with different parameters");
            }
            return prev;
        }

        OffsetDateTime now = jdbcTemplate.queryForObject("SELECT CURRENT_TIMESTAMP", OffsetDateTime.class);
        if (!"ACTIVE".equals(auction.status()) || now.isBefore(auction.startTime()) || !now.isBefore(auction.endTime())) {
            throw new AuctionClosedException();
        }
        if (auction.sellerId().equals(bidderId)) {
            throw new InvalidBidException("Seller cannot bid on own auction");
        }

        BigDecimal minBid = auction.currentPrice().add(auction.minimumIncrement());
        if (amount == null || amount.compareTo(minBid) < 0) {
            throw new InvalidBidException("Minimum bid is " + minBid);
        }

        Long bidId = jdbcTemplate.queryForObject(
            """
            INSERT INTO bids (auction_id, bidder_id, amount, request_id)
            VALUES (?, ?, ?, ?)
            RETURNING id
            """,
            Long.class, auctionId, bidderId, amount, requestId
        );

        jdbcTemplate.update(
            """
            UPDATE auctions
            SET current_price = ?, highest_bidder_id = ?,
                total_bids = total_bids + 1, version = version + 1,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """,
            amount, bidderId, auctionId
        );

        if (auction.highestBidderId() != null && !auction.highestBidderId().equals(bidderId)) {
            jdbcTemplate.update(
                """
                INSERT INTO notifications (user_id, type, title, message, payload)
                VALUES (?, 'OUTBID', 'You have been outbid', 'A higher bid was placed on an auction you bid on',
                        jsonb_build_object('auctionId', ?, 'newAmount', ?))
                """,
                auction.highestBidderId(), auctionId, amount);
        }

        Long seq = jdbcTemplate.queryForObject(
            "SELECT COALESCE(MAX(sequence_number), 0) + 1 FROM auction_events WHERE auction_id = ?",
            Long.class, auctionId
        );
        String payload = """
            {"bidId":%d,"auctionId":%d,"amount":%s}
            """.formatted(bidId, auctionId, amount);

        jdbcTemplate.update(
            """
            INSERT INTO auction_events (auction_id, event_type, sequence_number, payload)
            VALUES (?, 'BID_PLACED', ?, ?::jsonb)
            """,
            auctionId, seq, payload
        );

        return new BidResult(bidId, auctionId, bidderId, amount, "ACCEPTED");
    }

}
