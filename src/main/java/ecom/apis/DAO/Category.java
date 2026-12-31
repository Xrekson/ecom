package ecom.apis.DAO;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
@Table("categories")
public class Category{
    @Id Long id;
    Long parentId;
    String name;
    String slug;
    String description;
    boolean isActive;
    OffsetDateTime createdAt;
}
