package ecom.apis.repo;

import java.util.List;

import org.springframework.data.repository.CrudRepository;

import ecom.apis.DAO.AuctionWatchlist;

public interface AuctionWatchlistRepository extends CrudRepository<AuctionWatchlist, Long> {
    List<AuctionWatchlist> findByUserId(Long userId);
    boolean existsByAuctionIdAndUserId(Long auctionId, Long userId);
}
