package ecom.apis.DTO;

import ecom.apis.common.AddressType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AddressRequest(
    @NotNull AddressType addressType,
    @NotBlank @Size(max = 160) String recipientName,
    @Size(max = 30) String phone,
    @NotBlank @Size(max = 255) String addressLine1,
    @Size(max = 255) String addressLine2,
    @NotBlank @Size(max = 100) String city,
    @NotBlank @Size(max = 100) String state,
    @NotBlank @Size(max = 20) String postalCode,
    @NotBlank @Size(min = 2, max = 2) String countryCode,
    boolean isDefault
) {}
