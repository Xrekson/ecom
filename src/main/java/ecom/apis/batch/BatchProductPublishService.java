package ecom.apis.batch;

import ecom.apis.DAO.Product;
import ecom.apis.common.ProductStatus;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.repo.ProductRepository;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.data.RepositoryItemWriter;
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;

@Service
public class BatchProductPublishService {
    private static final int CHUNK_SIZE = 50;

    private final JobOperator jobOperator;
    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final ProductRepository productRepository;
    private final RepositoryItemWriter<Product> productWriter;

    public BatchProductPublishService(
        JobOperator jobOperator,
        JobRepository jobRepository,
        PlatformTransactionManager transactionManager,
        ProductRepository productRepository,
        RepositoryItemWriter<Product> productRepositoryItemWriter
    ) {
        this.jobOperator = jobOperator;
        this.jobRepository = jobRepository;
        this.transactionManager = transactionManager;
        this.productRepository = productRepository;
        this.productWriter = productRepositoryItemWriter;
    }

    public Map<String, Object> publishBatch(long sellerId, boolean isAdmin, List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            throw new IllegalArgumentException("Batch publish payload must contain at least one product ID");
        }
        List<Long> uniqueIds = productIds.stream().distinct().toList();
        if (uniqueIds.contains(null)) {
            throw new IllegalArgumentException("Product IDs must not contain null values");
        }

        ItemProcessor<Long, Product> processor = productId -> prepareForPublish(productId, sellerId, isAdmin);

        Step step = new StepBuilder("publishDraftProductsStep", jobRepository)
            .<Long, Product>chunk(CHUNK_SIZE)
            .transactionManager(transactionManager)
            .reader(new ListItemReader<>(uniqueIds))
            .processor(processor)
            .writer(productWriter)
            .build();

        Job job = new JobBuilder("batchProductPublishJob", jobRepository)
            .start(step)
            .build();

        JobParameters params = new JobParametersBuilder()
            .addString("runId", UUID.randomUUID().toString())
            .addLong("sellerId", sellerId)
            .addLong("itemCount", (long) uniqueIds.size())
            .addString("requestedAt", Instant.now().toString())
            .toJobParameters();

        try {
            JobExecution execution = jobOperator.start(job, params);
            StepExecution stepExecution = execution.getStepExecutions().stream().findFirst().orElse(null);
            if (!execution.getAllFailureExceptions().isEmpty()) {
                Throwable failure = execution.getAllFailureExceptions().getFirst();
                if (failure instanceof RuntimeException runtime) {
                    throw runtime;
                }
                throw new IllegalStateException("Batch product publish job failed: " + failure.getMessage(), failure);
            }
            return Map.of(
                "jobExecutionId", execution.getId(),
                "status", execution.getStatus().name(),
                "exitStatus", execution.getExitStatus().getExitCode(),
                "readCount", stepExecution == null ? 0 : stepExecution.getReadCount(),
                "writeCount", stepExecution == null ? 0 : stepExecution.getWriteCount(),
                "commitCount", stepExecution == null ? 0 : stepExecution.getCommitCount(),
                "rollbackCount", stepExecution == null ? 0 : stepExecution.getRollbackCount()
            );
        } catch (ResourceNotFoundException | AccessDeniedException | IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Batch product publish job failed: " + exception.getMessage(), exception);
        }
    }

    Product prepareForPublish(Long productId, long sellerId, boolean isAdmin) {
        Product product = productRepository.findById(productId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (!isAdmin && !Long.valueOf(sellerId).equals(product.getSellerId())) {
            throw new AccessDeniedException("You do not own product: " + productId);
        }
        if (product.getStatus() != ProductStatus.DRAFT) {
            throw new IllegalArgumentException("Only DRAFT products can be published: " + productId);
        }
        product.setStatus(ProductStatus.PUBLISHED);
        product.setUpdatedAt(OffsetDateTime.now());
        return product;
    }
}
