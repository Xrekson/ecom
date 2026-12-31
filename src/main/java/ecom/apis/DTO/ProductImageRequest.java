package ecom.apis.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ProductImageRequest(
    @NotBlank String imageUrl,
    @Size(max = 2000) String storageKey,
    @PositiveOrZero int displayOrder,
    boolean isPrimary
) {}
