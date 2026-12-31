package ecom.apis.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ecom.apis.DAO.Auction;
import ecom.apis.DAO.Category;
import ecom.apis.DAO.Product;
import ecom.apis.common.AuctionStatus;
import ecom.apis.common.ProductCondition;
import ecom.apis.common.ProductStatus;
import ecom.apis.repo.AuctionRepository;
import ecom.apis.repo.CategoryRepository;
import ecom.apis.repo.ProductRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.data.RepositoryItemWriter;

class ProductListingBatchTests {
    @Test
    void processesProductOnlyItemAsDraft() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        Category category = new Category();
        category.setId(1L);
        category.setActive(true);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

        ProductListingItemProcessor processor = new ProductListingItemProcessor(categoryRepository);
        ProductBatchItem item = new ProductBatchItem(
            10L, 1L, " Camera ", " camera-slug ", "Body only",
            ProductCondition.USED, "Canon", "AE-1",
            null, null, null, null, null, null);

        ProductListingPair pair = processor.process(item);
        assertEquals(ProductStatus.DRAFT, pair.product().getStatus());
        assertEquals("Camera", pair.product().getTitle());
        assertEquals("camera-slug", pair.product().getSlug());
        assertNull(pair.auction());
    }

    @Test
    void processesListingItemAsPublishedWithScheduledAuction() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        Category category = new Category();
        category.setId(2L);
        category.setActive(true);
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));

        ProductListingItemProcessor processor = new ProductListingItemProcessor(categoryRepository);
        OffsetDateTime start = OffsetDateTime.now().plusHours(2);
        OffsetDateTime end = start.plusDays(3);
        ProductBatchItem item = new ProductBatchItem(
            10L, 2L, "Watch", "watch-slug", "Mint",
            ProductCondition.LIKE_NEW, "Seiko", "SKX",
            new BigDecimal("100.00"), new BigDecimal("5.00"),
            new BigDecimal("120.00"), new BigDecimal("250.00"),
            start, end);

        ProductListingPair pair = processor.process(item);
        assertEquals(ProductStatus.PUBLISHED, pair.product().getStatus());
        assertNotNull(pair.auction());
        assertEquals(AuctionStatus.SCHEDULED, pair.auction().getStatus());
        assertEquals(new BigDecimal("100.00"), pair.auction().getCurrentPrice());
    }

    @Test
    void rejectsInactiveCategory() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        Category category = new Category();
        category.setId(3L);
        category.setActive(false);
        when(categoryRepository.findById(3L)).thenReturn(Optional.of(category));

        ProductListingItemProcessor processor = new ProductListingItemProcessor(categoryRepository);
        ProductBatchItem item = new ProductBatchItem(
            10L, 3L, "Phone", "phone-slug", null,
            ProductCondition.NEW, "Brand", "Model",
            null, null, null, null, null, null);

        assertThrows(IllegalArgumentException.class, () -> processor.process(item));
    }

    @Test
    void writerLinksGeneratedProductIdToAuctionBeforeSaving() throws Exception {
        ProductRepository productRepository = mock(ProductRepository.class);
        AuctionRepository auctionRepository = mock(AuctionRepository.class);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product p = invocation.getArgument(0);
            p.setId(42L);
            return p;
        });

        RepositoryItemWriter<Product> productWriter = new RepositoryItemWriter<>(productRepository);
        productWriter.setMethodName("save");
        productWriter.afterPropertiesSet();

        RepositoryItemWriter<Auction> auctionWriter = new RepositoryItemWriter<>(auctionRepository);
        auctionWriter.setMethodName("save");
        auctionWriter.afterPropertiesSet();

        ProductListingItemWriter writer = new ProductListingItemWriter(productWriter, auctionWriter);
        Product product = new Product();
        Auction auction = new Auction();

        writer.write(new Chunk<>(List.of(new ProductListingPair(product, auction))));

        assertEquals(42L, auction.getProductId());
        verify(productRepository).save(product);
        verify(auctionRepository).save(auction);
    }

    @Test
    void writerSkipsAuctionRepositoryWhenNoAuctionPresent() throws Exception {
        ProductRepository productRepository = mock(ProductRepository.class);
        AuctionRepository auctionRepository = mock(AuctionRepository.class);

        RepositoryItemWriter<Product> productWriter = new RepositoryItemWriter<>(productRepository);
        productWriter.setMethodName("save");
        productWriter.afterPropertiesSet();

        RepositoryItemWriter<Auction> auctionWriter = new RepositoryItemWriter<>(auctionRepository);
        auctionWriter.setMethodName("save");
        auctionWriter.afterPropertiesSet();

        ProductListingItemWriter writer = new ProductListingItemWriter(productWriter, auctionWriter);
        Product product = new Product();

        writer.write(new Chunk<>(List.of(new ProductListingPair(product, null))));

        verify(productRepository).save(product);
        verify(auctionRepository, never()).save(any(Auction.class));
    }
}
