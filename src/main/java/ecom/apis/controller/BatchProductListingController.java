package ecom.apis.controller;

import ecom.apis.batch.BatchProductListingService;
import ecom.apis.batch.BatchProductPublishService;
import ecom.apis.batch.ProductBatchItem;
import ecom.apis.security.CurrentUserService;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products/batch")
public class BatchProductListingController {
    private final BatchProductListingService batchProductListingService;
    private final BatchProductPublishService batchProductPublishService;
    private final CurrentUserService currentUserService;

    public BatchProductListingController(
        BatchProductListingService batchProductListingService,
        BatchProductPublishService batchProductPublishService,
        CurrentUserService currentUserService
    ) {
        this.batchProductListingService = batchProductListingService;
        this.batchProductPublishService = batchProductPublishService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    public Map<String, Object> createBatch(
        Authentication authentication,
        @RequestBody List<ProductBatchItem> items
    ) {
        currentUserService.requireRole(authentication, "SELLER");
        return batchProductListingService.runBatch(currentUserService.id(authentication), items);
    }

    @PostMapping("/publish")
    public Map<String, Object> publishBatch(
        Authentication authentication,
        @RequestBody List<Long> productIds
    ) {
        currentUserService.requireRole(authentication, "SELLER");
        return batchProductPublishService.publishBatch(
            currentUserService.id(authentication),
            currentUserService.hasRole(authentication, "ADMIN"),
            productIds);
    }
}
