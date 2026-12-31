package ecom.apis.service;

import ecom.apis.DTO.CategoryRequest;
import ecom.apis.common.ResourceNotFoundException;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class CategoryService {
    private final JdbcTemplate jdbcTemplate;

    public CategoryService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> list() {
        return jdbcTemplate.queryForList(
            "SELECT id, parent_id, name, slug, description, is_active, created_at FROM categories WHERE is_active = TRUE ORDER BY name");
    }

    public Map<String, Object> getBySlug(String slug) {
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

    public Map<String, Object> create(CategoryRequest request) {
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

    public Map<String, Object> update(long id, CategoryRequest request) {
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
