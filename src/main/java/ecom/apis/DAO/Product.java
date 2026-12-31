package ecom.apis.DAO;

import java.time.OffsetDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import ecom.apis.common.ProductCondition;
import ecom.apis.common.ProductStatus;
import lombok.Data;

@Data
@Table("products")
public class Product{
    @Id Long id;
    Long sellerId;
    Long categoryId;
    String title;
    String slug;
    String description;
    ProductCondition condition;
    String brand;
    String model;
    ProductStatus status;
    OffsetDateTime createdAt;
    OffsetDateTime updatedAt;
}
