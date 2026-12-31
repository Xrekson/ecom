package ecom.apis.batch;

import ecom.apis.DAO.Auction;
import ecom.apis.DAO.Category;
import ecom.apis.DAO.Product;
import ecom.apis.common.AuctionStatus;
import ecom.apis.common.ProductStatus;
import ecom.apis.repo.CategoryRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.springframework.batch.infrastructure.item.ItemProcessor;

public class ProductListingItemProcessor implements ItemProcessor<ProductBatchItem, ProductListingPair> {
    private final CategoryRepository categoryRepository;

    public ProductListingItemProcessor(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    public ProductListingPair process(ProductBatchItem item) {
        if (item.sellerId() == null || item.categoryId() == null
            || item.title() == null || item.title().isBlank()
            || item.slug() == null || item.slug().isBlank()
            || item.condition() == null) {
            throw new IllegalArgumentException("Required product fields are missing");
        }
        Category category = categoryRepository.findById(item.categoryId())
            .orElseThrow(() -> new IllegalArgumentException("Category not found: " + item.categoryId()));
        if (!category.isActive()) {
            throw new IllegalArgumentException("Category is inactive: " + item.categoryId());
        }

        boolean createAuction = item.startingPrice() != null;
        Product product = new Product();
        product.setSellerId(item.sellerId());
        product.setCategoryId(item.categoryId());
        product.setTitle(item.title().trim());
        product.setSlug(item.slug().trim());
        product.setDescription(item.description());
        product.setCondition(item.condition());
        product.setBrand(item.brand());
        product.setModel(item.model());
        product.setStatus(createAuction ? ProductStatus.PUBLISHED : ProductStatus.DRAFT);

        Auction auction = createAuction ? buildAuction(item) : null;
        return new ProductListingPair(product, auction);
    }

    private Auction buildAuction(ProductBatchItem item) {
        if (item.startingPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("startingPrice must be non-negative");
        }
        BigDecimal increment = item.minimumIncrement() == null ? BigDecimal.ONE : item.minimumIncrement();
        if (increment.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("minimumIncrement must be positive");
        }
        if (item.reservePrice() != null && item.reservePrice().compareTo(item.startingPrice()) < 0) {
            throw new IllegalArgumentException("reservePrice must be at least startingPrice");
        }
        if (item.buyNowPrice() != null && item.buyNowPrice().compareTo(item.startingPrice()) < 0) {
            throw new IllegalArgumentException("buyNowPrice must be at least startingPrice");
        }
        if (item.startTime() == null || item.endTime() == null || !item.endTime().isAfter(item.startTime())) {
            throw new IllegalArgumentException("Auction endTime must be after startTime");
        }

        Auction auction = new Auction();
        auction.setSellerId(item.sellerId());
        auction.setStartingPrice(item.startingPrice());
        auction.setCurrentPrice(item.startingPrice());
        auction.setMinimumIncrement(increment);
        auction.setReservePrice(item.reservePrice());
        auction.setBuyNowPrice(item.buyNowPrice());
        auction.setTotalBids(0);
        auction.setStartTime(item.startTime());
        auction.setEndTime(item.endTime());
        auction.setStatus(item.startTime().isAfter(OffsetDateTime.now())
            ? AuctionStatus.SCHEDULED
            : AuctionStatus.ACTIVE);
        auction.setVersion(0L);
        return auction;
    }
}
