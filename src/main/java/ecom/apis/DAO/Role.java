package ecom.apis.DAO;

import java.time.OffsetDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.Data;

@Data
@Table("roles")
public class Role{
    @Id Long id;
    String code;
    String name;
    OffsetDateTime createdAt;
}
