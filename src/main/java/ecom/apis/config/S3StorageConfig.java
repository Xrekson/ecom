package ecom.apis.config;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@ConditionalOnProperty(name = "app.storage.s3.enabled", havingValue = "true")
public class S3StorageConfig {
    @Bean(destroyMethod = "close")
    S3Client s3Client(
        @Value("${app.storage.s3.region}") String region,
        @Value("${app.storage.s3.bucket}") String bucket,
        @Value("${app.storage.s3.endpoint-url:}") String endpointUrl
    ) {
        validateSettings(region, bucket);
        var builder = S3Client.builder()
            .region(Region.of(region))
            .serviceConfiguration(S3Configuration.builder()
                .pathStyleAccessEnabled(!endpointUrl.isBlank())
                .build());
        if (!endpointUrl.isBlank()) {
            builder.endpointOverride(URI.create(endpointUrl));
        }
        return builder.build();
    }

    @Bean(destroyMethod = "close")
    S3Presigner s3Presigner(
        @Value("${app.storage.s3.region}") String region,
        @Value("${app.storage.s3.bucket}") String bucket,
        @Value("${app.storage.s3.endpoint-url:}") String endpointUrl
    ) {
        validateSettings(region, bucket);
        var builder = S3Presigner.builder()
            .region(Region.of(region))
            .serviceConfiguration(S3Configuration.builder()
                .pathStyleAccessEnabled(!endpointUrl.isBlank())
                .build());
        if (!endpointUrl.isBlank()) {
            builder.endpointOverride(URI.create(endpointUrl));
        }
        return builder.build();
    }

    private void validateSettings(String region, String bucket) {
        if (region.isBlank() || bucket.isBlank()) {
            throw new IllegalStateException("AWS_REGION and S3_BUCKET are required when S3_ENABLED=true");
        }
    }
}
