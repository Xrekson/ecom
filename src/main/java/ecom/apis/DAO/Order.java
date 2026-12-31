package ecom.apis.DAO;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import ecom.apis.common.OrderStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@Table("orders")
public class Order {
    @Id
    private Long id;
    private String orderNumber;
    private Long auctionId;
    private Long buyerId;
    private Long sellerId;
    private Long shippingAddressId;
    private BigDecimal subtotal;
    private BigDecimal shippingFee;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private OrderStatus status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
