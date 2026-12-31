package ecom.apis.security;

import ecom.apis.DAO.Role;
import ecom.apis.DAO.User;
import ecom.apis.repo.RoleRepository;
import ecom.apis.repo.UserRepository;
import java.util.Locale;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public DatabaseUserDetailsService(UserRepository userRepository, RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
            .orElseThrow(() -> new UsernameNotFoundException("Invalid username or password"));

        if (user.getStatus() != ecom.apis.common.UserStatus.ACTIVE) {
            throw new UsernameNotFoundException("Invalid username or password");
        }

        Role role = roleRepository.findById(user.getRoleId())
            .orElseThrow(() -> new UsernameNotFoundException("User role is not configured"));
        String authority = "ROLE_" + role.getCode().toUpperCase(Locale.ROOT);

        return org.springframework.security.core.userdetails.User
            .withUsername(user.getUsername())
            .password(user.getPasswordHash())
            .authorities(authority)
            .build();
    }
}
