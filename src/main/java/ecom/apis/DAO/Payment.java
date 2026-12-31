package ecom.apis.DAO;

import lombok.Data;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import ecom.apis.common.PaymentStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@Table("payments")
public class Payment {
    @Id
    private Long id;
    private Long orderId;
    private String provider;
    private String providerPaymentId;
    private BigDecimal amount;
    private String currency;
    private PaymentStatus status;
    private OffsetDateTime paidAt;
    private OffsetDateTime createdAt;
}
