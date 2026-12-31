package ecom.apis.service;

import java.util.Optional;

/**
 * Service for validating product-related business logic across controllers.
 */
public interface ProductValidationService {
    void validateProductCreation(Long sellerId, Long productId);

    Optional<Long> getOwnerId(Long productId);
}
