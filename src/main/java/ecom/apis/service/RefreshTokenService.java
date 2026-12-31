package ecom.apis.service;

import ecom.apis.common.InvalidRefreshTokenException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenService {
    private static final int TOKEN_BYTES = 32;
    private final JdbcTemplate jdbcTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public String issue(long userId) {
        String rawToken = newRawToken();
        jdbcTemplate.update(
            """
            INSERT INTO refresh_tokens (token_hash, user_id, expires_at)
            VALUES (?, ?, CURRENT_TIMESTAMP + INTERVAL '30 days')
            """,
            hash(rawToken), userId);
        return rawToken;
    }

    @Transactional
    public Rotation rotate(String rawToken) {
        if (rawToken == null || rawToken.length() != 43) {
            throw new InvalidRefreshTokenException();
        }
        String tokenHash = hash(rawToken);
        RotationSource source = jdbcTemplate.query(
            """
            SELECT r.user_id, r.expires_at, r.revoked_at, u.username, u.status, roles.code AS role_code,
                   CURRENT_TIMESTAMP AS database_time
            FROM refresh_tokens r
            JOIN users u ON u.id = r.user_id
            JOIN roles ON roles.id = u.role_id
            WHERE r.token_hash = ?
            FOR UPDATE OF r
            """,
            rs -> rs.next() ? new RotationSource(
                rs.getLong("user_id"),
                rs.getObject("expires_at", OffsetDateTime.class),
                rs.getObject("revoked_at", OffsetDateTime.class),
                rs.getString("username"),
                rs.getString("status"),
                rs.getString("role_code"),
                rs.getObject("database_time", OffsetDateTime.class)) : null,
            tokenHash);
        if (source == null || source.revokedAt() != null
            || !source.expiresAt().isAfter(source.databaseTime())
            || !"ACTIVE".equals(source.userStatus())) {
            throw new InvalidRefreshTokenException();
        }

        jdbcTemplate.update(
            "UPDATE refresh_tokens SET revoked_at = CURRENT_TIMESTAMP WHERE token_hash = ?",
            tokenHash);
        String replacement = newRawToken();
        jdbcTemplate.update(
            """
            INSERT INTO refresh_tokens (token_hash, user_id, expires_at)
            VALUES (?, ?, CURRENT_TIMESTAMP + INTERVAL '30 days')
            """,
            hash(replacement), source.userId());
        return new Rotation(source.username(), source.roleCode(), replacement);
    }

    @Transactional
    public void revoke(String rawToken) {
        if (rawToken != null && rawToken.length() == 43) {
            jdbcTemplate.update(
                """
                UPDATE refresh_tokens SET revoked_at = CURRENT_TIMESTAMP
                WHERE token_hash = ? AND revoked_at IS NULL
                """,
                hash(rawToken));
        }
    }

    private String newRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.US_ASCII));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private record RotationSource(
        long userId,
        OffsetDateTime expiresAt,
        OffsetDateTime revokedAt,
        String username,
        String userStatus,
        String roleCode,
        OffsetDateTime databaseTime
    ) {}

    public record Rotation(String username, String roleCode, String refreshToken) {}
}
