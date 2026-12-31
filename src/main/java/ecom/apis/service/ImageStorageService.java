package ecom.apis.service;

import ecom.apis.common.StorageUnavailableException;
import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

@Service
public class ImageStorageService {
    private final ObjectProvider<S3Client> s3ClientProvider;
    private final ObjectProvider<S3Presigner> presignerProvider;
    private final String bucket;
    private final long urlLifetimeMinutes;

    public ImageStorageService(
        ObjectProvider<S3Client> s3ClientProvider,
        ObjectProvider<S3Presigner> presignerProvider,
        @Value("${app.storage.s3.bucket:}") String bucket,
        @Value("${app.storage.s3.presigned-url-minutes:15}") long urlLifetimeMinutes
    ) {
        this.s3ClientProvider = s3ClientProvider;
        this.presignerProvider = presignerProvider;
        this.bucket = bucket;
        this.urlLifetimeMinutes = urlLifetimeMinutes;
        if (urlLifetimeMinutes < 1 || urlLifetimeMinutes > 1440) {
            throw new IllegalArgumentException("S3 URL lifetime must be between 1 and 1440 minutes");
        }
    }

    public void upload(String key, byte[] content, String contentType) {
        S3Client client = configuredClient();
        try {
            client.putObject(
                PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .contentType(contentType)
                    .contentLength((long) content.length)
                    .build(),
                RequestBody.fromBytes(content));
        } catch (SdkException exception) {
            throw new StorageUnavailableException("Could not upload product image to S3", exception);
        }
    }

    public String presignedUrl(String key) {
        S3Presigner presigner = presignerProvider.getIfAvailable();
        if (presigner == null) {
            throw new StorageUnavailableException("S3 image storage is not enabled");
        }
        try {
            return presigner.presignGetObject(
                GetObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofMinutes(urlLifetimeMinutes))
                    .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(key).build())
                    .build())
                .url()
                .toExternalForm();
        } catch (SdkException exception) {
            throw new StorageUnavailableException("Could not create a signed S3 image URL", exception);
        }
    }

    public void delete(String key) {
        try {
            configuredClient().deleteObject(
                DeleteObjectRequest.builder().bucket(bucket).key(key).build());
        } catch (SdkException exception) {
            throw new StorageUnavailableException("Could not delete product image from S3", exception);
        }
    }

    public String canonicalUrl(String key) {
        return "s3://" + bucket + "/" + key;
    }

    public String responseUrl(String storageKey, String storedUrl) {
        return storageKey == null ? storedUrl : presignedUrl(storageKey);
    }

    private S3Client configuredClient() {
        S3Client client = s3ClientProvider.getIfAvailable();
        if (client == null) {
            throw new StorageUnavailableException("S3 image storage is not enabled");
        }
        return client;
    }
}
