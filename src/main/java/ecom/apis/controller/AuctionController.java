package ecom.apis.controller;

import ecom.apis.DTO.AuctionRequest;
import ecom.apis.security.CurrentUserService;
import ecom.apis.service.AuctionService;
import ecom.apis.service.BuyNowService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auctions")
public class AuctionController {
    private final AuctionService auctionService;
    private final CurrentUserService currentUserService;
    private final BuyNowService buyNowService;

    public AuctionController(
        AuctionService auctionService,
        CurrentUserService currentUserService,
        BuyNowService buyNowService
    ) {
        this.auctionService = auctionService;
        this.currentUserService = currentUserService;
        this.buyNowService = buyNowService;
    }

    @GetMapping
    public Map<String, Object> list(
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return auctionService.list(status, page, size);
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(@PathVariable long id) {
        return auctionService.get(id);
    }

    @PostMapping
    public Map<String, Object> create(Authentication authentication, @Valid @RequestBody AuctionRequest request) {
        currentUserService.requireRole(authentication, "SELLER");
        return auctionService.create(currentUserService.id(authentication), request);
    }

    @PostMapping("/{id}/buy-now")
    public Map<String, Object> buyNow(Authentication authentication, @PathVariable long id) {
        return buyNowService.buyNow(id, currentUserService.id(authentication));
    }

    @PostMapping("/{id}/cancel")
    public Map<String, Object> cancel(Authentication authentication, @PathVariable long id) {
        currentUserService.requireRole(authentication, "SELLER");
        return auctionService.cancel(currentUserService.id(authentication), id);
    }

    @GetMapping("/{id}/bids")
    public Map<String, Object> bids(
        @PathVariable long id,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return auctionService.bids(id, page, size);
    }
}
