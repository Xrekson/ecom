package ecom.apis.DTO;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BidResult{
    Long bidId;
    Long auctionId;
    Long bidderId;
    BigDecimal amount;
    String status;
}
