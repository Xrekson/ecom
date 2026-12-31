package ecom.apis.batch;

import ecom.apis.DAO.Auction;
import ecom.apis.DAO.Product;

public record ProductListingPair(Product product, Auction auction) {}
