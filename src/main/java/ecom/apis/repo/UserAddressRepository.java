package ecom.apis.repo;

import java.util.List;
import org.springframework.data.repository.CrudRepository;
import ecom.apis.DAO.UserAddress;

public interface UserAddressRepository extends CrudRepository<UserAddress, Long> {
    List<UserAddress> findByUserIdOrderByIsDefaultDescCreatedAtDesc(Long userId);
}
