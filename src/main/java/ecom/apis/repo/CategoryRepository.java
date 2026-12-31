package ecom.apis.repo;

import org.springframework.data.repository.CrudRepository;

import ecom.apis.DAO.Category;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends CrudRepository<Category, Long> {
    Optional<Category> findBySlug(String slug);
    List<Category> findByIsActiveTrueOrderByNameAsc();
}
