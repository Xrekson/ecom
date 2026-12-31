package ecom.apis.service;

import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.common.StorageUnavailableException;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductImageService {
    private static final Logger logger = LoggerFactory.getLogger(ProductImageService.class);
    private static final long MAX_IMAGE_BYTES = 5 * 1024 * 1024;
    private final JdbcTemplate jdbcTemplate;
    private final ImageStorageService imageStorageService;

    public ProductImageService(JdbcTemplate jdbcTemplate, ImageStorageService imageStorageService) {
        this.jdbcTemplate = jdbcTemplate;
        this.imageStorageService = imageStorageService;
    }

    @Transactional
    public Map<String, Object> upload(
        long productId,
        long sellerId,
        MultipartFile file,
        int displayOrder,
        boolean primary
    ) {
        if (displayOrder < 0) {
            throw new IllegalArgumentException("displayOrder must be non-negative");
        }
        Long ownedProduct = jdbcTemplate.query(
            "SELECT id FROM products WHERE id = ? AND seller_id = ? AND status = 'DRAFT' FOR UPDATE",
            rs -> rs.next() ? rs.getLong(1) : null,
            productId, sellerId);
        if (ownedProduct == null) {
            throw new ResourceNotFoundException("Draft product not found");
        }
        if (file == null || file.isEmpty() || file.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Image file must be between 1 byte and 5 MB");
        }

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw new StorageUnavailableException("Could not read uploaded image", exception);
        }
        if (content.length == 0 || content.length > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Image file must be between 1 byte and 5 MB");
        }
        String contentType = detectContentType(content);
        String extension = switch (contentType) {
            case "image/png" -> "png";
            case "image/jpeg" -> "jpg";
            case "image/webp" -> "webp";
            default -> throw new IllegalArgumentException("Only PNG, JPEG, and WebP images are supported");
        };
        String key = "products/" + productId + "/" + UUID.randomUUID() + "." + extension;
        imageStorageService.upload(key, content, contentType);
        registerRollbackCleanup(key);

        if (primary) {
            jdbcTemplate.update("UPDATE product_images SET is_primary = FALSE WHERE product_id = ?", productId);
        }
        Long imageId = jdbcTemplate.queryForObject(
            """
            INSERT INTO product_images (product_id, image_url, storage_key, display_order, is_primary)
            VALUES (?, ?, ?, ?, ?)
            RETURNING id
            """,
            Long.class,
            productId, imageStorageService.canonicalUrl(key), key, displayOrder, primary);
        Map<String, Object> result = jdbcTemplate.queryForMap("SELECT * FROM product_images WHERE id = ?", imageId);
        result.put("image_url", imageStorageService.presignedUrl(key));
        return result;
    }

    @Transactional
    public void delete(long productId, long imageId, long sellerId) {
        String storageKey = jdbcTemplate.query(
            """
            SELECT i.storage_key
            FROM product_images i
            JOIN products p ON p.id = i.product_id
            WHERE i.id = ? AND p.id = ? AND p.seller_id = ? AND p.status = 'DRAFT'
            FOR UPDATE OF p, i
            """,
            rs -> rs.next() ? rs.getString("storage_key") : null,
            imageId, productId, sellerId);
        if (storageKey == null && !Boolean.TRUE.equals(jdbcTemplate.queryForObject(
            """
            SELECT EXISTS (
                SELECT 1 FROM product_images i
                JOIN products p ON p.id = i.product_id
                WHERE i.id = ? AND p.id = ? AND p.seller_id = ? AND p.status = 'DRAFT'
            )
            """,
            Boolean.class,
            imageId, productId, sellerId))) {
            throw new ResourceNotFoundException("Product image not found");
        }
        int deleted = jdbcTemplate.update(
            """
            DELETE FROM product_images i USING products p
            WHERE i.id = ? AND i.product_id = p.id AND p.id = ?
              AND p.seller_id = ? AND p.status = 'DRAFT'
            """,
            imageId, productId, sellerId);
        if (deleted == 0) {
            throw new ResourceNotFoundException("Product image not found");
        }
        if (storageKey != null) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        imageStorageService.delete(storageKey);
                    } catch (StorageUnavailableException exception) {
                        logger.error("Could not remove deleted product image object {}", storageKey, exception);
                    }
                }
            });
        }
    }

    private String detectContentType(byte[] content) {
        if (content.length >= 8
            && (content[0] & 0xff) == 0x89
            && content[1] == 0x50 && content[2] == 0x4e && content[3] == 0x47
            && content[4] == 0x0d && content[5] == 0x0a
            && content[6] == 0x1a && content[7] == 0x0a) {
            return "image/png";
        }
        if (content.length >= 3 && (content[0] & 0xff) == 0xff
            && (content[1] & 0xff) == 0xd8 && (content[2] & 0xff) == 0xff) {
            return "image/jpeg";
        }
        if (content.length >= 12
            && content[0] == 'R' && content[1] == 'I' && content[2] == 'F' && content[3] == 'F'
            && content[8] == 'W' && content[9] == 'E' && content[10] == 'B' && content[11] == 'P') {
            return "image/webp";
        }
        throw new IllegalArgumentException("File content is not a supported image format");
    }

    private void registerRollbackCleanup(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    try {
                        imageStorageService.delete(key);
                    } catch (StorageUnavailableException exception) {
                        logger.error("Could not clean up rolled-back product image object {}", key, exception);
                    }
                }
            }
        });
    }
}
