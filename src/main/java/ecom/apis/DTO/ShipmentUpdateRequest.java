package ecom.apis.DTO;

import ecom.apis.common.ShipmentStatus;
import jakarta.validation.constraints.Size;

public record ShipmentUpdateRequest(
    @Size(max = 100) String carrier,
    @Size(max = 160) String trackingNumber,
    ShipmentStatus status
) {}
