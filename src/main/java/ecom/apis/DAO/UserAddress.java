package ecom.apis.DAO;

import java.time.OffsetDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import ecom.apis.common.AddressType;
import lombok.Data;

@Data
@Table("user_addresses")
public class UserAddress{
    @Id Long id;
    Long userId;
    AddressType addressType;
    String recipientName;
    String phone;
    String addressLine1;
    String addressLine2;
    String city;
    String state;
    String postalCode;
    String countryCode;
    boolean isDefault;
    OffsetDateTime createdAt;
}
