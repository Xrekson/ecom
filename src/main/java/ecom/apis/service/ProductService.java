package ecom.apis.service;

import ecom.apis.DTO.ProductRequest;
import ecom.apis.common.ProductStatus;
import ecom.apis.common.ResourceNotFoundException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ProductService {
    private final JdbcTemplate jdbcTemplate;

    public ProductService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Object> list(String status, int page, int size) {
        validatePage(page, size);
        ProductStatus productStatus = status == null
            ? ProductStatus.PUBLISHED
            : ProductStatus.valueOf(status.toUpperCase(Locale.ROOT));
        List<Map<String, Object>> items = jdbcTemplate.queryForList(
            """
            SELECT id, seller_id, category_id, title, slug, description,
                   condition, brand, model, status, created_at, updated_at
            FROM products
            WHERE status = ?
            ORDER BY created_at DESC, id DESC
            LIMIT ? OFFSET ?
            """,
            productStatus.name(), size, (long) page * size);
        return Map.of("items", items, "page", page, "size", size);
    }

    public Map<String, Object> get(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
            """
            SELECT id, seller_id, category_id, title, slug, description,
                   condition, brand, model, status, created_at, updated_at
            FROM products
            WHERE id = ? AND status = 'PUBLISHED'
            """,
            id);
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Product not found");
        }
        return rows.getFirst();
    }

    public Map<String, Object> create(long sellerId, ProductRequest request) {
        Boolean categoryActive = jdbcTemplate.query(
            "SELECT is_active FROM categories WHERE id = ?",
            rs -> rs.next() ? rs.getBoolean(1) : null,
            request.categoryId());
        if (!Boolean.TRUE.equals(categoryActive)) {
            throw new IllegalArgumentException("Category must exist and be active");
        }
        Long id = jdbcTemplate.queryForObject(
            """
            INSERT INTO products (
                seller_id, category_id, title, slug, description, condition, brand, model, status
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'DRAFT')
            RETURNING id
            """,
            Long.class,
            sellerId,
            request.categoryId(),
            request.title().trim(),
            request.slug().trim(),
            request.description(),
            request.condition().name(),
            request.brand(),
            request.model());
        return jdbcTemplate.queryForMap(
            """
            SELECT id, seller_id, category_id, title, slug, description,
                   condition, brand, model, status, created_at, updated_at
            FROM products
            WHERE id = ?
            """,
            id);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Invalid pagination parameters");
        }
    }
}
