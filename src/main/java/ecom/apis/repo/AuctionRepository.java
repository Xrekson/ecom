package ecom.apis.repo;

import java.util.List;

import org.springframework.data.repository.CrudRepository;

import ecom.apis.DAO.Auction;
import ecom.apis.common.AuctionStatus;

public interface AuctionRepository extends CrudRepository<Auction, Long> {
    List<Auction> findByStatus(AuctionStatus status);
    List<Auction> findBySellerId(Long sellerId);
}
