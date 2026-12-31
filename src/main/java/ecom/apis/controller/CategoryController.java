package ecom.apis.controller;

import ecom.apis.DTO.CategoryRequest;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.security.CurrentUserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {
    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;

    public CategoryController(JdbcTemplate jdbcTemplate, CurrentUserService currentUserService) {
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return jdbcTemplate.queryForList(
            "SELECT id, parent_id, name, slug, description, is_active, created_at FROM categories WHERE is_active = TRUE ORDER BY name");
    }

    @GetMapping("/{slug}")
    public Map<String, Object> get(@PathVariable String slug) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
            """
            SELECT id, parent_id, name, slug, description, is_active, created_at
            FROM categories WHERE slug = ? AND is_active = TRUE
            """,
            slug);
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Category not found");
        }
        return rows.getFirst();
    }

    @PostMapping
    public Map<String, Object> create(Authentication authentication, @Valid @RequestBody CategoryRequest request) {
        currentUserService.requireRole(authentication, "ADMIN");
        if (request.parentId() != null && !Boolean.TRUE.equals(jdbcTemplate.query(
            "SELECT is_active FROM categories WHERE id = ?",
            rs -> rs.next() ? rs.getBoolean(1) : null,
            request.parentId()))) {
            throw new IllegalArgumentException("Parent category must exist and be active");
        }
        Long id = jdbcTemplate.queryForObject(
            """
            INSERT INTO categories (parent_id, name, slug, description, is_active)
            VALUES (?, ?, ?, ?, ?)
            RETURNING id
            """,
            Long.class,
            request.parentId(), request.name().trim(), request.slug().trim(), request.description(),
            request.isActive() == null || request.isActive());
        return jdbcTemplate.queryForMap(
            "SELECT id, parent_id, name, slug, description, is_active, created_at FROM categories WHERE id = ?",
            id);
    }

    @PatchMapping("/{id}")
    public Map<String, Object> update(
        Authentication authentication,
        @PathVariable long id,
        @Valid @RequestBody CategoryRequest request
    ) {
        currentUserService.requireRole(authentication, "ADMIN");
        int updated = jdbcTemplate.update(
            """
            UPDATE categories SET parent_id = ?, name = ?, slug = ?, description = ?, is_active = COALESCE(?, is_active)
            WHERE id = ?
            """,
            request.parentId(), request.name().trim(), request.slug().trim(),
            request.description(), request.isActive(), id);
        if (updated == 0) {
            throw new ResourceNotFoundException("Category not found");
        }
        return jdbcTemplate.queryForMap(
            "SELECT id, parent_id, name, slug, description, is_active, created_at FROM categories WHERE id = ?",
            id);
    }
}
