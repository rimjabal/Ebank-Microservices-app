package ecommsapp.creditservice.events;

public interface DecisionEventPublisher {

    void publish(CreditDecisionEvent event);
}
