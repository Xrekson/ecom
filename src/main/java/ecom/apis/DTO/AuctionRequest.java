package ecom.apis.DTO;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record AuctionRequest(
    @NotNull Long productId,
    @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal startingPrice,
    @NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal minimumIncrement,
    @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal reservePrice,
    @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal buyNowPrice,
    @NotNull OffsetDateTime startTime,
    @NotNull OffsetDateTime endTime
) {}
