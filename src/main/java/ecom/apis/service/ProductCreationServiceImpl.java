package ecom.apis.service;

import ecom.apis.common.ResourceNotFoundException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProductCreationServiceImpl implements ProductCreationService {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void validateProductOwnership(Long sellerId, Long productId) {
        if (sellerId == null || productId == null) {
            throw new IllegalArgumentException("sellerId and productId are required");
        }
        Long ownerId = getOwnerId(productId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (!ownerId.equals(sellerId)) {
            throw new AccessDeniedException("You do not own this product");
        }
    }

    @Override
    public Optional<Long> getOwnerId(Long productId) {
        if (productId == null) {
            throw new IllegalArgumentException("productId is required");
        }
        Long ownerId = jdbcTemplate.query(
            "SELECT seller_id FROM products WHERE id = ?",
            rs -> rs.next() ? rs.getLong("seller_id") : null,
            productId);
        return Optional.ofNullable(ownerId);
    }
}