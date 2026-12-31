package ecom.apis.batch;

import ecom.apis.common.ProductCondition;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record ProductBatchItem(
    Long sellerId,
    Long categoryId,
    String title,
    String slug,
    String description,
    ProductCondition condition,
    String brand,
    String model,
    BigDecimal startingPrice,
    BigDecimal minimumIncrement,
    BigDecimal reservePrice,
    BigDecimal buyNowPrice,
    OffsetDateTime startTime,
    OffsetDateTime endTime
) {}
