package ecom.apis.repo;

import java.util.List;

import org.springframework.data.repository.CrudRepository;

import ecom.apis.DAO.ProductImage;

public interface ProductImageRepository extends CrudRepository<ProductImage, Long> {
    List<ProductImage> findByProductIdOrderByDisplayOrderAsc(Long productId);
}
