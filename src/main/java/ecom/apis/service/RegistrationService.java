package ecom.apis.service;

import ecom.apis.DAO.Role;
import ecom.apis.DTO.RegisterRequest;
import ecom.apis.common.ResourceNotFoundException;
import ecom.apis.repo.RoleRepository;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class RegistrationService {
    private final JdbcTemplate jdbcTemplate;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(
        JdbcTemplate jdbcTemplate,
        RoleRepository roleRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Map<String, Object> register(RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must be at most 72 UTF-8 bytes");
        }
        Role buyerRole = roleRepository.findByCode("BUYER")
            .orElseThrow(() -> new ResourceNotFoundException("BUYER role is not configured"));
        Long id = jdbcTemplate.queryForObject(
            """
            INSERT INTO users (role_id, username, email, password_hash, first_name, last_name, phone)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            RETURNING id
            """,
            Long.class,
            buyerRole.getId(),
            request.username().trim(),
            request.email().trim().toLowerCase(Locale.ROOT),
            passwordEncoder.encode(request.password()),
            request.firstName().trim(),
            request.lastName() == null ? null : request.lastName().trim(),
            request.phone());

        return jdbcTemplate.queryForMap(
            "SELECT id, username, email, first_name, last_name, phone, status, email_verified, created_at FROM users WHERE id = ?",
            id);
    }
}
