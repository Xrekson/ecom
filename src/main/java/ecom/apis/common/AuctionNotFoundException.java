package ecom.apis.common;

public class AuctionNotFoundException extends RuntimeException {
    public AuctionNotFoundException(Long id) { super("Auction not found: " + id); }
}
