package ecom.apis.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
    Long parentId,
    @NotBlank @Size(max = 120) String name,
    @NotBlank @Size(max = 150) String slug,
    String description,
    Boolean isActive
) {}
