package ecom.apis.batch;

import java.time.Instant;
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
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;

@Service
public class BatchProductListingService {
    private static final int CHUNK_SIZE = 50;

    private final JobOperator jobOperator;
    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final ProductListingItemProcessor processor;
    private final ProductListingItemWriter writer;

    public BatchProductListingService(
        JobOperator jobOperator,
        JobRepository jobRepository,
        PlatformTransactionManager transactionManager,
        ProductListingItemProcessor processor,
        ProductListingItemWriter writer
    ) {
        this.jobOperator = jobOperator;
        this.jobRepository = jobRepository;
        this.transactionManager = transactionManager;
        this.processor = processor;
        this.writer = writer;
    }

    public Map<String, Object> runBatch(long sellerId, List<ProductBatchItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Batch payload must contain at least one item");
        }
        List<ProductBatchItem> scopedItems = items.stream()
            .map(item -> new ProductBatchItem(
                sellerId,
                item.categoryId(),
                item.title(),
                item.slug(),
                item.description(),
                item.condition(),
                item.brand(),
                item.model(),
                item.startingPrice(),
                item.minimumIncrement(),
                item.reservePrice(),
                item.buyNowPrice(),
                item.startTime(),
                item.endTime()))
            .toList();

        Step step = new StepBuilder("createProductListingsStep", jobRepository)
            .<ProductBatchItem, ProductListingPair>chunk(CHUNK_SIZE)
            .transactionManager(transactionManager)
            .reader(new ListItemReader<>(scopedItems))
            .processor(processor)
            .writer(writer)
            .build();

        Job job = new JobBuilder("batchProductListingJob", jobRepository)
            .start(step)
            .build();

        JobParameters params = new JobParametersBuilder()
            .addString("runId", UUID.randomUUID().toString())
            .addLong("sellerId", sellerId)
            .addLong("itemCount", (long) scopedItems.size())
            .addString("requestedAt", Instant.now().toString())
            .toJobParameters();

        try {
            JobExecution execution = jobOperator.start(job, params);
            StepExecution stepExecution = execution.getStepExecutions().stream().findFirst().orElse(null);
            return Map.of(
                "jobExecutionId", execution.getId(),
                "status", execution.getStatus().name(),
                "exitStatus", execution.getExitStatus().getExitCode(),
                "readCount", stepExecution == null ? 0 : stepExecution.getReadCount(),
                "writeCount", stepExecution == null ? 0 : stepExecution.getWriteCount(),
                "commitCount", stepExecution == null ? 0 : stepExecution.getCommitCount(),
                "rollbackCount", stepExecution == null ? 0 : stepExecution.getRollbackCount()
            );
        } catch (Exception exception) {
            throw new IllegalStateException("Batch product listing job failed: " + exception.getMessage(), exception);
        }
    }
}
