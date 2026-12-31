package ecom.apis.controller;

import ecom.apis.DTO.BidResult;
import ecom.apis.DTO.PlaceBidRequest;
import ecom.apis.security.CurrentUserService;
import ecom.apis.service.BidService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auctions/{auctionId}/bids")
public class BidController {
    private final BidService bidService;
    private final CurrentUserService currentUserService;

    public BidController(BidService bidService, CurrentUserService currentUserService) {
        this.bidService = bidService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    public ResponseEntity<BidResult> placeBid(
        Authentication authentication,
        @PathVariable Long auctionId,
        @Valid @RequestBody PlaceBidRequest request
    ) {
        BidResult result = bidService.placeBid(
            auctionId,
            currentUserService.id(authentication),
            request.getAmount(),
            request.getRequestId());
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }
}
