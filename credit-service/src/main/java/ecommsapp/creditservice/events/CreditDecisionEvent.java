package ecommsapp.creditservice.events;

/**
 * Event published on Kafka when an advisor accepts or refuses a request.
 * {@code eventId} is derived from the request reference: since a decision is final, the same
 * decision always produces the same id, which lets consumers ignore duplicates.
 */
public record CreditDecisionEvent(
        String eventId,
        String reference,
        Long customerId,
        String status,
        String motif,
        double amount,
        int durationMonths,
        String decidedAt
) {
}
