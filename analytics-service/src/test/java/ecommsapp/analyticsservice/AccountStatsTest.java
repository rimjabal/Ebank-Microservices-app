package ecommsapp.analyticsservice;

import ecommsapp.analyticsservice.model.AccountStats;
import ecommsapp.analyticsservice.model.OperationEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountStatsTest {

    @Test
    void aggregatesCountsAndAmountsByType() {
        AccountStats stats = new AccountStats();
        stats.add("ACC-1", event("DEBIT", 100, 1_000L));
        stats.add("ACC-1", event("CREDIT", 250.5, 2_000L));
        stats.add("ACC-1", event("DEBIT", 40, 1_500L));

        assertEquals("ACC-1", stats.getAccountId());
        assertEquals(3, stats.getOperationCount());
        assertEquals(2, stats.getDebitCount());
        assertEquals(1, stats.getCreditCount());
        assertEquals(140d, stats.getTotalDebits());
        assertEquals(250.5d, stats.getTotalCredits());
        assertEquals(2_000L, stats.getLastOperationAt());
    }

    private OperationEvent event(String type, double amount, long timestamp) {
        OperationEvent event = new OperationEvent();
        event.setAccountId("ACC-1");
        event.setType(type);
        event.setAmount(amount);
        event.setTimestamp(timestamp);
        return event;
    }
}
