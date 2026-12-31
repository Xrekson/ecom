package ecom.apis.DTO;

import ecom.apis.common.ProductCondition;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProductRequest(
    @NotNull Long categoryId,
    @NotBlank @Size(max = 200) String title,
    @NotBlank @Size(max = 220) String slug,
    String description,
    @NotNull ProductCondition condition,
    @Size(max = 120) String brand,
    @Size(max = 120) String model
) {}
