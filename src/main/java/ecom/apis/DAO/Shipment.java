package ecom.apis.DAO;

import ecom.apis.common.ShipmentStatus;
import java.time.OffsetDateTime;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Data
@Table("shipments")
public class Shipment {
    @Id
    private Long id;
    private Long orderId;
    private String carrier;
    private String trackingNumber;
    private ShipmentStatus status;
    private OffsetDateTime shippedAt;
    private OffsetDateTime deliveredAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
