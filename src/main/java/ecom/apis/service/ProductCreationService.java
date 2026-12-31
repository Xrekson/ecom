package ecom.apis.service;

import java.util.Optional;

/**
 * Service for validating product ownership and creation logic.
 */
public interface ProductCreationService {
    Optional<Long> getOwnerId(Long productId);

    void validateProductOwnership(Long sellerId, Long productId);
}
