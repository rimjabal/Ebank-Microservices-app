package ecommsapp.analyticsservice.model;

/** Indicators of one account inside one time window. Times are epoch milliseconds. */
public record WindowStats(
        String accountId,
        long windowStart,
        long windowEnd,
        long operationCount,
        double totalDebits,
        double totalCredits
) {
}
