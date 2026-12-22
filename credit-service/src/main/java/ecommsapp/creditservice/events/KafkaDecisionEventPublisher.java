package ecommsapp.creditservice.events;

import ecommsapp.creditservice.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes decision events to the Kafka topic {@code credit-decisions}.
 * If the broker cannot be reached, the notification is stored directly so that the client is
 * still informed; should Kafka deliver the event later as well, the consumer ignores it.
 */
@Component
public class KafkaDecisionEventPublisher implements DecisionEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaDecisionEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    public KafkaDecisionEventPublisher(KafkaTemplate<String, String> kafkaTemplate,
                                       NotificationService notificationService) {
        this.kafkaTemplate = kafkaTemplate;
        this.notificationService = notificationService;
    }

    @Override
    public void publish(CreditDecisionEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(KafkaTopics.CREDIT_DECISIONS, event.reference(), payload)
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            fallback(event, error);
                        }
                    });
        } catch (RuntimeException error) {
            fallback(event, error);
        }
    }

    private void fallback(CreditDecisionEvent event, Throwable error) {
        log.warn("Kafka unavailable for event {} ({}): storing the notification directly.",
                event.eventId(), error.getMessage());
        try {
            notificationService.handle(event);
        } catch (RuntimeException e) {
            log.error("Unable to store notification for event {}", event.eventId(), e);
        }
    }
}
