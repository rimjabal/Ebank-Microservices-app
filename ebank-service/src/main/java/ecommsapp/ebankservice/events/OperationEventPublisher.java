package ecommsapp.ebankservice.events;

import ecommsapp.ebankservice.entities.AccountOperation;
import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes one event per recorded operation. The account id is the record key, so all the
 * operations of an account land in the same partition and are aggregated in order by
 * analytics-service.
 */
@Component
public class OperationEventPublisher {

    public static final String TOPIC = "bank-operations";

    private static final Logger log = LoggerFactory.getLogger(OperationEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    public OperationEventPublisher(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Bean
    public NewTopic bankOperationsTopic() {
        return TopicBuilder.name(TOPIC).partitions(1).replicas(1).build();
    }

    public void publish(AccountOperation operation) {
        OperationEvent event = new OperationEvent(
                operation.getId(),
                operation.getAccountId(),
                operation.getType().name(),
                operation.getAmount(),
                System.currentTimeMillis());
        try {
            kafkaTemplate.send(TOPIC, operation.getAccountId(), objectMapper.writeValueAsString(event))
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            log.warn("Operation {} was saved but its event could not be published: {}",
                                    operation.getId(), error.getMessage());
                        }
                    });
        } catch (RuntimeException error) {
            log.warn("Operation {} was saved but its event could not be published: {}",
                    operation.getId(), error.getMessage());
        }
    }
}
