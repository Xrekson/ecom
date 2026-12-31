package ecom.apis.common;

public class AuctionClosedException extends RuntimeException {
    public AuctionClosedException() { super("Auction is not active or has already ended"); }
}
