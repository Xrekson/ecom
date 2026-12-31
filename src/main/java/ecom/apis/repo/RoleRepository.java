package ecom.apis.repo;
import java.util.Optional;
import org.springframework.data.repository.CrudRepository;
import ecom.apis.DAO.Role;

public interface RoleRepository extends CrudRepository<Role, Long> {
    Optional<Role> findByCode(String code);
}
