package ecom.apis.DAO;

import java.time.OffsetDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("auction_watchlists")
public class AuctionWatchlist{
    @Id Long id;
    Long auctionId;
    Long userId;
    OffsetDateTime createdAt;
}
