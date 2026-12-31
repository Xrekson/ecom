package ecom.apis.DAO;

import java.time.OffsetDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.Data;

@Data
@Table("product_images")
public class ProductImage{
    @Id Long id;
    Long productId;
    String imageUrl;
    String storageKey;
    int displayOrder;
    boolean isPrimary;
    OffsetDateTime createdAt;
}
