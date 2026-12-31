package ecom.apis.controller;

import ecom.apis.DTO.RegisterRequest;
import ecom.apis.DTO.LoginRequest;
import ecom.apis.service.RegistrationService;
import ecom.apis.service.RefreshTokenService;
import ecom.apis.repo.UserRepository;
import ecom.apis.common.ResourceNotFoundException;
import jakarta.validation.Valid;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.time.Duration;
import java.util.Map;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final RegistrationService registrationService;
    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final RefreshTokenService refreshTokenService;
    private final UserRepository userRepository;
    private final boolean refreshCookieSecure;

    public AuthController(
        RegistrationService registrationService,
        AuthenticationManager authenticationManager,
        JwtEncoder jwtEncoder,
        RefreshTokenService refreshTokenService,
        UserRepository userRepository,
        @Value("${app.security.refresh-cookie-secure:true}") boolean refreshCookieSecure
    ) {
        this.registrationService = registrationService;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.refreshTokenService = refreshTokenService;
        this.userRepository = userRepository;
        this.refreshCookieSecure = refreshCookieSecure;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(registrationService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        Authentication authenticated = authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated(
                request.username(),
                request.password()));
        List<String> roles = authenticated.getAuthorities().stream()
            .map(authority -> authority.getAuthority())
            .toList();
        long userId = userRepository.findByUsername(authenticated.getName())
            .orElseThrow(() -> new ResourceNotFoundException("Authenticated user no longer exists"))
            .getId();
        String refreshToken = refreshTokenService.issue(userId);
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, refreshCookie(refreshToken).toString())
            .body(new TokenResponse(accessToken(authenticated.getName(), roles), "Bearer", 900));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
        @CookieValue(name = "refresh_token", required = false) String refreshToken
    ) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(refreshToken);
        String accessToken = accessToken(
            rotation.username(),
            List.of("ROLE_" + rotation.roleCode().toUpperCase(java.util.Locale.ROOT)));
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, refreshCookie(rotation.refreshToken()).toString())
            .body(new TokenResponse(accessToken, "Bearer", 900));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
        @CookieValue(name = "refresh_token", required = false) String refreshToken
    ) {
        refreshTokenService.revoke(refreshToken);
        ResponseCookie expiredCookie = ResponseCookie.from("refresh_token", "")
            .httpOnly(true)
            .secure(refreshCookieSecure)
            .sameSite("Strict")
            .path("/api/v1/auth")
            .maxAge(Duration.ZERO)
            .build();
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, expiredCookie.toString())
            .build();
    }

    private String accessToken(String username, List<String> roles) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(15, ChronoUnit.MINUTES);
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer("ecom-apis")
            .subject(username)
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .claim("roles", roles)
            .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
            JwsHeader.with(MacAlgorithm.HS256).build(),
            claims)).getTokenValue();
    }

    private ResponseCookie refreshCookie(String value) {
        return ResponseCookie.from("refresh_token", value)
            .httpOnly(true)
            .secure(refreshCookieSecure)
            .sameSite("Strict")
            .path("/api/v1/auth")
            .maxAge(Duration.ofDays(30))
            .build();
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {}
}
