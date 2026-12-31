package ecom.apis.controller;

import ecom.apis.security.CurrentUserService;
import ecom.apis.service.WatchlistService;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WatchlistController {
    private final WatchlistService watchlistService;
    private final CurrentUserService currentUserService;

    public WatchlistController(WatchlistService watchlistService, CurrentUserService currentUserService) {
        this.watchlistService = watchlistService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/api/v1/users/me/watchlist")
    public Map<String, Object> list(
        Authentication authentication,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return watchlistService.list(currentUserService.id(authentication), page, size);
    }

    @PostMapping("/api/v1/auctions/{auctionId}/watchlist")
    public Map<String, Object> add(Authentication authentication, @PathVariable long auctionId) {
        return watchlistService.add(currentUserService.id(authentication), auctionId);
    }

    @DeleteMapping("/api/v1/auctions/{auctionId}/watchlist")
    public void remove(Authentication authentication, @PathVariable long auctionId) {
        watchlistService.remove(currentUserService.id(authentication), auctionId);
    }
}
