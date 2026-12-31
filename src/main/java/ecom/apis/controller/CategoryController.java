package ecom.apis.controller;

import ecom.apis.DTO.CategoryRequest;
import ecom.apis.security.CurrentUserService;
import ecom.apis.service.CategoryService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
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
    private final CategoryService categoryService;
    private final CurrentUserService currentUserService;

    public CategoryController(CategoryService categoryService, CurrentUserService currentUserService) {
        this.categoryService = categoryService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return categoryService.list();
    }

    @GetMapping("/{slug}")
    public Map<String, Object> get(@PathVariable String slug) {
        return categoryService.getBySlug(slug);
    }

    @PostMapping
    public Map<String, Object> create(Authentication authentication, @Valid @RequestBody CategoryRequest request) {
        currentUserService.requireRole(authentication, "ADMIN");
        return categoryService.create(request);
    }

    @PatchMapping("/{id}")
    public Map<String, Object> update(
        Authentication authentication,
        @PathVariable long id,
        @Valid @RequestBody CategoryRequest request
    ) {
        currentUserService.requireRole(authentication, "ADMIN");
        return categoryService.update(id, request);
    }
}
