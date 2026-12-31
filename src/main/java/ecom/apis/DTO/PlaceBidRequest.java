package ecom.apis.DTO;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class PlaceBidRequest{
    @NotNull @DecimalMin(value = "0.01")
    BigDecimal amount;
    @NotNull UUID requestId;
}
