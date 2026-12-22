package ecommsapp.analyticsservice.model;

/**
 * Indicators computed by Kafka Streams for one account, either since the beginning
 * or inside one time window.
 */
public class AccountStats {

    private String accountId;
    private long operationCount;
    private long debitCount;
    private long creditCount;
    private double totalDebits;
    private double totalCredits;
    private long lastOperationAt;

    /** Aggregator: folds one more operation into these indicators. */
    public AccountStats add(String accountId, OperationEvent event) {
        this.accountId = accountId;
        this.operationCount++;
        if ("DEBIT".equalsIgnoreCase(event.getType())) {
            this.debitCount++;
            this.totalDebits += event.getAmount();
        } else {
            this.creditCount++;
            this.totalCredits += event.getAmount();
        }
        this.lastOperationAt = Math.max(this.lastOperationAt, event.getTimestamp());
        return this;
    }

    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }

    public long getOperationCount() {
        return operationCount;
    }

    public void setOperationCount(long operationCount) {
        this.operationCount = operationCount;
    }

    public long getDebitCount() {
        return debitCount;
    }

    public void setDebitCount(long debitCount) {
        this.debitCount = debitCount;
    }

    public long getCreditCount() {
        return creditCount;
    }

    public void setCreditCount(long creditCount) {
        this.creditCount = creditCount;
    }

    public double getTotalDebits() {
        return totalDebits;
    }

    public void setTotalDebits(double totalDebits) {
        this.totalDebits = totalDebits;
    }

    public double getTotalCredits() {
        return totalCredits;
    }

    public void setTotalCredits(double totalCredits) {
        this.totalCredits = totalCredits;
    }

    public long getLastOperationAt() {
        return lastOperationAt;
    }

    public void setLastOperationAt(long lastOperationAt) {
        this.lastOperationAt = lastOperationAt;
    }
}
