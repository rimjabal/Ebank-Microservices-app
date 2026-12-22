package ecommsapp.creditservice.events;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopics {

    public static final String CREDIT_DECISIONS = "credit-decisions";

    @Bean
    public NewTopic creditDecisionsTopic() {
        return TopicBuilder.name(CREDIT_DECISIONS).partitions(1).replicas(1).build();
    }
}
