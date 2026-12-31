package ecom.apis.DAO;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("bids")
public class Bid{
    @Id Long id;
    Long auctionId;
    Long bidderId;
    BigDecimal amount;
    UUID requestId;
    OffsetDateTime createdAt;
}
