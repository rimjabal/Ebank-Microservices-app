package ecommsapp.creditservice.events;

import ecommsapp.creditservice.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Consumes decision events and turns each distinct event into exactly one notification. */
@Component
public class DecisionEventListener {

    private static final Logger log = LoggerFactory.getLogger(DecisionEventListener.class);

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    public DecisionEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @KafkaListener(topics = KafkaTopics.CREDIT_DECISIONS)
    public void onDecision(String payload) {
        CreditDecisionEvent event;
        try {
            event = objectMapper.readValue(payload, CreditDecisionEvent.class);
        } catch (RuntimeException e) {
            log.warn("Ignoring unreadable decision event: {}", payload);
            return;
        }
        if (event.eventId() == null || event.customerId() == null) {
            log.warn("Ignoring incomplete decision event: {}", payload);
            return;
        }
        boolean created = notificationService.handle(event);
        log.info(created ? "Notification created for event {}" : "Duplicate event {} ignored",
                event.eventId());
    }
}
