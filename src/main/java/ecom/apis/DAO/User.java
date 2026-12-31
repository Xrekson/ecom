package ecom.apis.DAO;

import java.time.OffsetDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import ecom.apis.common.UserStatus;
import lombok.Data;

@Data
@Table("users")
public class User{
    @Id Long id;
    Long roleId;
    String username;
    String email;
    String passwordHash;
    String firstName;
    String lastName;
    String phone;
    UserStatus status;
    boolean emailVerified;
    OffsetDateTime createdAt;
    OffsetDateTime updatedAt;

}
