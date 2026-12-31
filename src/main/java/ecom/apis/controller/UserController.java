package ecom.apis.controller;

import ecom.apis.DTO.AddressRequest;
import ecom.apis.security.CurrentUserService;
import ecom.apis.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
public class UserController {
    private final UserService userService;
    private final CurrentUserService currentUserService;

    public UserController(UserService userService, CurrentUserService currentUserService) {
        this.userService = userService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> profile(Authentication authentication) {
        return userService.profile(currentUserService.id(authentication));
    }

    @PatchMapping
    public Map<String, Object> updateProfile(Authentication authentication, @RequestBody Map<String, String> fields) {
        return userService.updateProfile(currentUserService.id(authentication), fields);
    }

    @GetMapping("/addresses")
    public List<Map<String, Object>> addresses(Authentication authentication) {
        return userService.addresses(currentUserService.id(authentication));
    }

    @PostMapping("/addresses")
    public Map<String, Object> createAddress(
        Authentication authentication,
        @Valid @RequestBody AddressRequest request
    ) {
        return userService.createAddress(currentUserService.id(authentication), request);
    }

    @PutMapping("/addresses/{addressId}")
    public Map<String, Object> updateAddress(
        Authentication authentication,
        @PathVariable long addressId,
        @Valid @RequestBody AddressRequest request
    ) {
        return userService.updateAddress(currentUserService.id(authentication), addressId, request);
    }

    @DeleteMapping("/addresses/{addressId}")
    public void deleteAddress(Authentication authentication, @PathVariable long addressId) {
        userService.deleteAddress(currentUserService.id(authentication), addressId);
    }

    @GetMapping("/bids")
    public Map<String, Object> bids(
        Authentication authentication,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return userService.bids(currentUserService.id(authentication), page, size);
    }

    @GetMapping("/auctions")
    public List<Map<String, Object>> sellerAuctions(Authentication authentication) {
        return userService.sellerAuctions(currentUserService.id(authentication));
    }
}
