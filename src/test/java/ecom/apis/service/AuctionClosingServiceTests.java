package ecom.apis.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class AuctionClosingServiceTests {
    @Test
    void doesNotCreateOrderWhenReservePriceWasNotMet() {
        JdbcTemplate jdbcTemplate = org.mockito.Mockito.mock(JdbcTemplate.class);
        AuctionClosingService service = new AuctionClosingService(jdbcTemplate);
        Map<String, Object> auction = new HashMap<>();
        auction.put("seller_id", 10L);
        auction.put("highest_bidder_id", 20L);
        auction.put("current_price", new BigDecimal("90.00"));
        auction.put("reserve_price", new BigDecimal("100.00"));

        when(jdbcTemplate.queryForList(anyString(), eq(Long.class))).thenReturn(List.of(5L));
        when(jdbcTemplate.queryForMap(anyString(), eq(5L))).thenReturn(auction);
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(1L);

        assertEquals(1, service.closeExpiredAuctions());
        verify(jdbcTemplate, never()).update(startsWith("INSERT INTO orders"), any(Object[].class));
    }

    @Test
    void createsOrderWhenReservePriceIsMet() {
        JdbcTemplate jdbcTemplate = org.mockito.Mockito.mock(JdbcTemplate.class);
        AuctionClosingService service = new AuctionClosingService(jdbcTemplate);
        Map<String, Object> auction = new HashMap<>();
        auction.put("seller_id", 10L);
        auction.put("highest_bidder_id", 20L);
        auction.put("current_price", new BigDecimal("100.00"));
        auction.put("reserve_price", new BigDecimal("100.00"));

        when(jdbcTemplate.queryForList(anyString(), eq(Long.class))).thenReturn(List.of(5L));
        when(jdbcTemplate.queryForMap(anyString(), eq(5L))).thenReturn(auction);
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(1L);

        assertEquals(1, service.closeExpiredAuctions());
        verify(jdbcTemplate).update(startsWith("INSERT INTO orders"), any(Object[].class));
    }
}
