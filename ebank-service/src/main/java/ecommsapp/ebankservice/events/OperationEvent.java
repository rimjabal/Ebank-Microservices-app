package ecommsapp.ebankservice.events;

/** Event published on the Kafka topic {@code bank-operations} after each recorded operation. */
public record OperationEvent(
        Long operationId,
        String accountId,
        String type,
        double amount,
        long timestamp
) {
}
