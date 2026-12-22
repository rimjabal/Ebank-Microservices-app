package ecommsapp.analyticsservice.model;

import java.util.List;

/** Payload polled by the Angular dashboard. */
public record AnalyticsSummary(
        String streamsState,
        long generatedAt,
        int windowSeconds,
        long operationCount,
        double totalDebits,
        double totalCredits,
        List<AccountStats> accounts,
        List<WindowStats> windows
) {
}
