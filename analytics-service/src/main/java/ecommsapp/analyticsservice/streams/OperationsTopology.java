package ecommsapp.analyticsservice.streams;

import ecommsapp.analyticsservice.model.AccountStats;
import ecommsapp.analyticsservice.model.OperationEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.KGroupedStream;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.kstream.TimeWindows;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.Stores;
import org.apache.kafka.streams.state.WindowStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Duration;

/**
 * Kafka Streams topology.
 *
 * <pre>
 * bank-operations (key = accountId, value = JSON event)
 *        |
 *        +--> aggregate per account                -> store "account-totals"
 *        +--> aggregate per account and per window -> store "account-windows"
 * </pre>
 *
 * Both state stores are queried by {@link AnalyticsQueryService} to feed the dashboard.
 * They are kept in memory and rebuilt from their Kafka changelog topics at startup.
 */
@Configuration
public class OperationsTopology {

    public static final String TOPIC = "bank-operations";
    public static final String TOTALS_STORE = "account-totals";
    public static final String WINDOWS_STORE = "account-windows";

    @Value("${analytics.window-seconds:60}")
    private int windowSeconds;

    @Value("${analytics.retention-hours:24}")
    private int retentionHours;

    /** Makes sure the source topic exists before the stream starts. */
    @Bean
    public NewTopic bankOperationsTopic() {
        return TopicBuilder.name(TOPIC).partitions(1).replicas(1).build();
    }

    @Bean
    public KStream<String, String> operationsStream(StreamsBuilder builder) {
        Serde<String> stringSerde = Serdes.String();
        Serde<OperationEvent> eventSerde = JsonSerdes.of(OperationEvent.class);
        Serde<AccountStats> statsSerde = JsonSerdes.of(AccountStats.class);
        Duration windowSize = Duration.ofSeconds(windowSeconds);
        Duration retention = Duration.ofHours(retentionHours);

        KStream<String, String> raw = builder.stream(TOPIC, Consumed.with(stringSerde, stringSerde));

        KGroupedStream<String, OperationEvent> byAccount = raw
                .mapValues(json -> JsonSerdes.parseOrNull(json, OperationEvent.class))
                .filter((accountId, event) -> accountId != null && event != null)
                .groupByKey(Grouped.with(stringSerde, eventSerde));

        // Indicators per account since the beginning.
        Materialized<String, AccountStats, KeyValueStore<Bytes, byte[]>> totals =
                Materialized.as(Stores.inMemoryKeyValueStore(TOTALS_STORE));
        byAccount.aggregate(
                AccountStats::new,
                (accountId, event, stats) -> stats.add(accountId, event),
                totals.withKeySerde(stringSerde).withValueSerde(statsSerde));

        // Indicators per account and per period (tumbling time windows).
        Materialized<String, AccountStats, WindowStore<Bytes, byte[]>> windows =
                Materialized.as(Stores.inMemoryWindowStore(WINDOWS_STORE, retention, windowSize, false));
        byAccount.windowedBy(TimeWindows.ofSizeWithNoGrace(windowSize))
                .aggregate(
                        AccountStats::new,
                        (accountId, event, stats) -> stats.add(accountId, event),
                        windows.withKeySerde(stringSerde).withValueSerde(statsSerde));

        return raw;
    }
}
