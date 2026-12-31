package ecom.apis.repo;

import org.springframework.data.repository.CrudRepository;
import ecom.apis.DAO.User;
import java.util.Optional;

public interface UserRepository extends CrudRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findByEmail(String email);
}
