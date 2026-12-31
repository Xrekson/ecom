package ecom.apis.repo;

import ecom.apis.DAO.Product;
import ecom.apis.common.ProductStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.CrudRepository;

public interface ProductRepository extends CrudRepository<Product, Long> {
    Optional<Product> findBySlug(String slug);
    List<Product> findBySellerId(Long sellerId);
    List<Product> findByStatus(ProductStatus status);
}
