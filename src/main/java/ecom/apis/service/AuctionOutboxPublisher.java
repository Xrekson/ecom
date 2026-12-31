package ecom.apis.service;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class AuctionOutboxPublisher {
    private static final Logger logger = LoggerFactory.getLogger(AuctionOutboxPublisher.class);
    private final JdbcTemplate jdbcTemplate;
    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    public AuctionOutboxPublisher(
        JdbcTemplate jdbcTemplate,
        SimpMessagingTemplate messagingTemplate,
        ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.messagingTemplate = messagingTemplate;
        this.objectMapper = objectMapper;
    }

    private record PendingEvent(
        long id,
        long auctionId,
        String eventType,
        long sequenceNumber,
        String payload
    ) {}

    @Scheduled(fixedDelay = 500)
    @Transactional
    public void publishPendingEvents() {
        List<PendingEvent> events = jdbcTemplate.query(
            """
            SELECT e.id, e.auction_id, e.event_type, e.sequence_number, e.payload::text AS payload
            FROM auction_events e
            WHERE e.published_at IS NULL
              AND NOT EXISTS (
                  SELECT 1 FROM auction_events earlier
                  WHERE earlier.auction_id = e.auction_id
                    AND earlier.sequence_number < e.sequence_number
                    AND earlier.published_at IS NULL
              )
            ORDER BY e.created_at, e.id
            LIMIT 100
            FOR UPDATE OF e SKIP LOCKED
            """,
            (rs, rowNum) -> new PendingEvent(
                rs.getLong("id"),
                rs.getLong("auction_id"),
                rs.getString("event_type"),
                rs.getLong("sequence_number"),
                rs.getString("payload")));

        for (PendingEvent event : events) {
            try {
                JsonNode payload = objectMapper.readTree(event.payload());
                messagingTemplate.convertAndSend(
                    "/topic/auction/" + event.auctionId(),
                    new AuctionEventMessage(
                        event.id(),
                        event.auctionId(),
                        event.eventType(),
                        event.sequenceNumber(),
                        payload));
                jdbcTemplate.update(
                    """
                    UPDATE auction_events
                    SET published_at = CURRENT_TIMESTAMP, attempts = attempts + 1
                    WHERE id = ?
                    """,
                    event.id());
            } catch (JacksonException | MessagingException exception) {
                jdbcTemplate.update(
                    "UPDATE auction_events SET attempts = attempts + 1 WHERE id = ?",
                    event.id());
                logger.error("Could not publish auction outbox event {}", event.id(), exception);
            }
        }
    }

    public record AuctionEventMessage(
        long eventId,
        long auctionId,
        String eventType,
        long sequenceNumber,
        JsonNode payload
    ) {}
}
