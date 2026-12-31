package ecom.apis.DAO;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import ecom.apis.common.AuctionStatus;
import lombok.Data;

@Data
@Table("auctions")
public class Auction{
    @Id Long id;
    Long productId;
    Long sellerId;
    BigDecimal startingPrice;
    BigDecimal currentPrice;
    BigDecimal minimumIncrement;
    BigDecimal reservePrice;
    BigDecimal buyNowPrice;
    Long highestBidderId;
    Integer totalBids;
    OffsetDateTime startTime;
    OffsetDateTime endTime;
    AuctionStatus status;
    Long version;
    OffsetDateTime createdAt;
    OffsetDateTime updatedAt;
}
