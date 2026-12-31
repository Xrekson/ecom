package ecom.apis.scheduler;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import ecom.apis.service.AuctionClosingService;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class AuctionClosingScheduler {
    private final AuctionClosingService closingService;

    @Scheduled(fixedDelay = 1000)
    public void closeExpiredAuctions() {
        closingService.activateScheduledAuctions();
        closingService.closeExpiredAuctions();
    }
}
