package ecom.apis.controller;

import ecom.apis.DTO.AddressRequest;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.security.CurrentUserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api/v1/users/me")
public class UserController {
    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;

    public UserController(JdbcTemplate jdbcTemplate, CurrentUserService currentUserService) {
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> profile(Authentication authentication) {
        return jdbcTemplate.queryForMap(
            """
            SELECT id, username, email, first_name, last_name, phone, status,
                   email_verified, created_at, updated_at
            FROM users WHERE id = ?
            """,
            currentUserService.id(authentication));
    }

    @PatchMapping
    public Map<String, Object> updateProfile(Authentication authentication, @RequestBody Map<String, String> fields) {
        long userId = currentUserService.id(authentication);
        String firstName = fields.get("firstName");
        String lastName = fields.get("lastName");
        String phone = fields.get("phone");
        if (firstName != null && (firstName.isBlank() || firstName.length() > 100)
            || lastName != null && lastName.length() > 100
            || phone != null && phone.length() > 30) {
            throw new IllegalArgumentException("Profile field length is invalid");
        }
        jdbcTemplate.update(
            """
            UPDATE users
            SET first_name = COALESCE(?, first_name),
                last_name = COALESCE(?, last_name),
                phone = COALESCE(?, phone),
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """,
            firstName, lastName, phone, userId);
        return profile(authentication);
    }

    @GetMapping("/addresses")
    public List<Map<String, Object>> addresses(Authentication authentication) {
        return jdbcTemplate.queryForList(
            """
            SELECT id, address_type, recipient_name, phone, address_line1, address_line2,
                   city, state, postal_code, country_code, is_default, created_at
            FROM user_addresses WHERE user_id = ?
            ORDER BY is_default DESC, created_at DESC
            """,
            currentUserService.id(authentication));
    }

    @PostMapping("/addresses")
    @Transactional
    public Map<String, Object> createAddress(
        Authentication authentication,
        @Valid @RequestBody AddressRequest request
    ) {
        long userId = currentUserService.id(authentication);
        validateCountryCode(request.countryCode());
        if (request.isDefault()) {
            lockUser(userId);
            clearOtherDefaults(userId, request.addressType().name());
        }
        Long id = jdbcTemplate.queryForObject(
            """
            INSERT INTO user_addresses (
                user_id, address_type, recipient_name, phone, address_line1, address_line2,
                city, state, postal_code, country_code, is_default
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            RETURNING id
            """,
            Long.class,
            userId, request.addressType().name(), request.recipientName().trim(), request.phone(),
            request.addressLine1().trim(), request.addressLine2(), request.city().trim(),
            request.state().trim(), request.postalCode().trim(),
            request.countryCode().toUpperCase(java.util.Locale.ROOT), request.isDefault());
        return jdbcTemplate.queryForMap(
            """
            SELECT id, address_type, recipient_name, phone, address_line1, address_line2,
                   city, state, postal_code, country_code, is_default, created_at
            FROM user_addresses WHERE id = ? AND user_id = ?
            """,
            id, userId);
    }

    @PutMapping("/addresses/{addressId}")
    @Transactional
    public Map<String, Object> updateAddress(
        Authentication authentication,
        @PathVariable long addressId,
        @Valid @RequestBody AddressRequest request
    ) {
        long userId = currentUserService.id(authentication);
        validateCountryCode(request.countryCode());
        if (request.isDefault()) {
            lockUser(userId);
            clearOtherDefaults(userId, request.addressType().name());
        }
        int changed = jdbcTemplate.update(
            """
            UPDATE user_addresses
            SET address_type = ?, recipient_name = ?, phone = ?, address_line1 = ?,
                address_line2 = ?, city = ?, state = ?, postal_code = ?, country_code = ?, is_default = ?
            WHERE id = ? AND user_id = ?
            """,
            request.addressType().name(), request.recipientName().trim(), request.phone(),
            request.addressLine1().trim(), request.addressLine2(), request.city().trim(),
            request.state().trim(), request.postalCode().trim(),
            request.countryCode().toUpperCase(java.util.Locale.ROOT), request.isDefault(), addressId, userId);
        if (changed == 0) {
            throw new ResourceNotFoundException("Address not found");
        }
        return jdbcTemplate.queryForMap(
            "SELECT id, address_type, recipient_name, phone, address_line1, address_line2, city, state, postal_code, country_code, is_default, created_at FROM user_addresses WHERE id = ?",
            addressId);
    }

    @DeleteMapping("/addresses/{addressId}")
    public void deleteAddress(Authentication authentication, @PathVariable long addressId) {
        int deleted = jdbcTemplate.update(
            "DELETE FROM user_addresses WHERE id = ? AND user_id = ?",
            addressId, currentUserService.id(authentication));
        if (deleted == 0) {
            throw new ResourceNotFoundException("Address not found");
        }
    }

    @GetMapping("/bids")
    public Map<String, Object> bids(
        Authentication authentication,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
        List<Map<String, Object>> items = jdbcTemplate.queryForList(
            """
            SELECT b.id, b.auction_id, b.amount, b.created_at,
                   a.status AS auction_status, a.end_time, p.title, p.slug
            FROM bids b
            JOIN auctions a ON a.id = b.auction_id
            JOIN products p ON p.id = a.product_id
            WHERE b.bidder_id = ?
            ORDER BY b.created_at DESC, b.id DESC
            LIMIT ? OFFSET ?
            """,
            currentUserService.id(authentication), size, (long) page * size);
        return Map.of("items", items, "page", page, "size", size);
    }

    @GetMapping("/auctions")
    public List<Map<String, Object>> sellerAuctions(Authentication authentication) {
        return jdbcTemplate.queryForList(
            """
            SELECT a.id, a.product_id, a.starting_price, a.current_price,
                   a.minimum_increment, a.reserve_price, a.buy_now_price, a.total_bids,
                   a.start_time, a.end_time, a.status, a.version, a.created_at, a.updated_at,
                   p.title, p.slug
            FROM auctions a JOIN products p ON p.id = a.product_id
            WHERE a.seller_id = ?
            ORDER BY a.created_at DESC
            """,
            currentUserService.id(authentication));
    }

    private void validateCountryCode(String code) {
        if (code == null || !code.matches("[A-Za-z]{2}")) {
            throw new IllegalArgumentException("countryCode must be a two-letter code");
        }
    }

    private void lockUser(long userId) {
        jdbcTemplate.queryForObject("SELECT id FROM users WHERE id = ? FOR UPDATE", Long.class, userId);
    }

    private void clearOtherDefaults(long userId, String addressType) {
        jdbcTemplate.update(
            """
            UPDATE user_addresses
            SET is_default = FALSE
            WHERE user_id = ? AND (
                ? = 'BOTH' OR address_type = ? OR address_type = 'BOTH'
            )
            """,
            userId, addressType, addressType);
    }
}
