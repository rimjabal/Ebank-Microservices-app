package ecommsapp.ebankbot.credit;

import java.time.LocalDateTime;

/** State of a credit request being negotiated with one Telegram client. */
public class CreditConversation {

    public enum Step {
        AWAITING_AMOUNT,
        AWAITING_DURATION,
        AWAITING_CONFIRMATION
    }

    private Step step = Step.AWAITING_AMOUNT;
    private double amount;
    private int durationMonths;
    private final LocalDateTime startedAt = LocalDateTime.now();

    public Step getStep() {
        return step;
    }

    public void setStep(Step step) {
        this.step = step;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public int getDurationMonths() {
        return durationMonths;
    }

    public void setDurationMonths(int durationMonths) {
        this.durationMonths = durationMonths;
    }

    public boolean isExpired() {
        return startedAt.plusMinutes(10).isBefore(LocalDateTime.now());
    }
}
