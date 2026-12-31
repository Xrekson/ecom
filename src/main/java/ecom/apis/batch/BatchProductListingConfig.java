package ecom.apis.batch;

import ecom.apis.DAO.Auction;
import ecom.apis.DAO.Product;
import ecom.apis.repo.AuctionRepository;
import ecom.apis.repo.CategoryRepository;
import ecom.apis.repo.ProductRepository;
import java.util.List;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemReader;
import org.springframework.batch.infrastructure.item.data.RepositoryItemWriter;
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class BatchProductListingConfig {
    private static final int CHUNK_SIZE = 50;

    @Bean
    RepositoryItemWriter<Product> productRepositoryItemWriter(ProductRepository productRepository) {
        RepositoryItemWriter<Product> writer = new RepositoryItemWriter<>(productRepository);
        writer.setMethodName("save");
        return writer;
    }

    @Bean
    RepositoryItemWriter<Auction> auctionRepositoryItemWriter(AuctionRepository auctionRepository) {
        RepositoryItemWriter<Auction> writer = new RepositoryItemWriter<>(auctionRepository);
        writer.setMethodName("save");
        return writer;
    }

    @Bean
    ProductListingItemProcessor productListingItemProcessor(CategoryRepository categoryRepository) {
        return new ProductListingItemProcessor(categoryRepository);
    }

    @Bean
    ProductListingItemWriter productListingItemWriter(
        RepositoryItemWriter<Product> productRepositoryItemWriter,
        RepositoryItemWriter<Auction> auctionRepositoryItemWriter
    ) {
        return new ProductListingItemWriter(productRepositoryItemWriter, auctionRepositoryItemWriter);
    }

    @Bean
    ItemReader<ProductBatchItem> productBatchItemReader() {
        return new ListItemReader<>(List.of());
    }

    @Bean
    Step createProductListingsStep(
        JobRepository jobRepository,
        PlatformTransactionManager transactionManager,
        ItemReader<ProductBatchItem> productBatchItemReader,
        ProductListingItemProcessor productListingItemProcessor,
        ProductListingItemWriter productListingItemWriter
    ) {
        return new StepBuilder("createProductListingsStep", jobRepository)
            .<ProductBatchItem, ProductListingPair>chunk(CHUNK_SIZE)
            .transactionManager(transactionManager)
            .reader(productBatchItemReader)
            .processor(productListingItemProcessor)
            .writer(productListingItemWriter)
            .build();
    }

    @Bean
    Job batchProductListingJob(JobRepository jobRepository, Step createProductListingsStep) {
        return new JobBuilder("batchProductListingJob", jobRepository)
            .start(createProductListingsStep)
            .build();
    }
}
