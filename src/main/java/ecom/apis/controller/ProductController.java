package ecom.apis.controller;

import ecom.apis.DTO.ProductRequest;
import ecom.apis.common.ProductStatus;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.security.CurrentUserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;

    public ProductController(JdbcTemplate jdbcTemplate, CurrentUserService currentUserService) {
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> list(
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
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

    @GetMapping("/{id}")
    public Map<String, Object> get(@PathVariable long id) {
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

    @PostMapping
    public Map<String, Object> create(
        Authentication authentication,
        @Valid @RequestBody ProductRequest request
    ) {
        currentUserService.requireRole(authentication, "SELLER");
        long sellerId = currentUserService.id(authentication);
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
