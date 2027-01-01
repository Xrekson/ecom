package ecom.apis.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ecom.apis.DAO.Product;
import ecom.apis.common.ProductStatus;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.repo.ProductRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.infrastructure.item.data.RepositoryItemWriter;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;

class BatchProductPublishServiceTests {
    private final ProductRepository productRepository = mock(ProductRepository.class);
    @SuppressWarnings("unchecked")
    private final RepositoryItemWriter<Product> productWriter = mock(RepositoryItemWriter.class);
    private final BatchProductPublishService service = new BatchProductPublishService(
        mock(JobOperator.class),
        mock(JobRepository.class),
        mock(PlatformTransactionManager.class),
        productRepository,
        productWriter
    );

    @Test
    void promotesDraftProductOwnedBySellerToPublished() {
        Product product = new Product();
        product.setId(7L);
        product.setSellerId(10L);
        product.setStatus(ProductStatus.DRAFT);
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));

        Product result = service.prepareForPublish(7L, 10L, false);
        assertEquals(ProductStatus.PUBLISHED, result.getStatus());
        assertNotNull(result.getUpdatedAt());
    }

    @Test
    void rejectsProductNotOwnedByNonAdminSeller() {
        Product product = new Product();
        product.setId(7L);
        product.setSellerId(99L);
        product.setStatus(ProductStatus.DRAFT);
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));

        assertThrows(AccessDeniedException.class, () -> service.prepareForPublish(7L, 10L, false));
    }

    @Test
    void allowsAdminToPublishAnyDraftProduct() {
        Product product = new Product();
        product.setId(7L);
        product.setSellerId(99L);
        product.setStatus(ProductStatus.DRAFT);
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));

        Product result = service.prepareForPublish(7L, 1L, true);
        assertEquals(ProductStatus.PUBLISHED, result.getStatus());
    }

    @Test
    void rejectsNonDraftProduct() {
        Product product = new Product();
        product.setId(7L);
        product.setSellerId(10L);
        product.setStatus(ProductStatus.PUBLISHED);
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));

        assertThrows(IllegalArgumentException.class, () -> service.prepareForPublish(7L, 10L, false));
    }

    @Test
    void rejectsMissingProductAndEmptyBatch() {
        when(productRepository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.prepareForPublish(404L, 10L, false));
        assertThrows(IllegalArgumentException.class, () -> service.publishBatch(10L, false, List.of()));
    }
}
