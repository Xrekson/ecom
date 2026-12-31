package ecom.apis.DTO;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotBlank;

public record ChangeRoleRequest(
    @NotBlank @Pattern(regexp = "BUYER|SELLER", flags = Pattern.Flag.CASE_INSENSITIVE) String roleCode
) {}
