package ecom.apis.batch;

import ecom.apis.DAO.Auction;
import ecom.apis.DAO.Product;
import java.util.ArrayList;
import java.util.List;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.data.RepositoryItemWriter;

public class ProductListingItemWriter implements ItemWriter<ProductListingPair> {
    private final RepositoryItemWriter<Product> productWriter;
    private final RepositoryItemWriter<Auction> auctionWriter;

    public ProductListingItemWriter(
        RepositoryItemWriter<Product> productWriter,
        RepositoryItemWriter<Auction> auctionWriter
    ) {
        this.productWriter = productWriter;
        this.auctionWriter = auctionWriter;
    }

    @Override
    public void write(Chunk<? extends ProductListingPair> chunk) throws Exception {
        List<Product> products = new ArrayList<>(chunk.size());
        for (ProductListingPair pair : chunk) {
            products.add(pair.product());
        }
        productWriter.write(new Chunk<>(products));

        List<Auction> auctions = new ArrayList<>();
        for (ProductListingPair pair : chunk) {
            if (pair.auction() != null) {
                pair.auction().setProductId(pair.product().getId());
                auctions.add(pair.auction());
            }
        }
        if (!auctions.isEmpty()) {
            auctionWriter.write(new Chunk<>(auctions));
        }
    }
}
