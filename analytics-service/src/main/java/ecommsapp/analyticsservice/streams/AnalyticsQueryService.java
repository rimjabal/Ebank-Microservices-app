package ecommsapp.analyticsservice.streams;

import ecommsapp.analyticsservice.model.AccountStats;
import ecommsapp.analyticsservice.model.AnalyticsSummary;
import ecommsapp.analyticsservice.model.WindowStats;
import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StoreQueryParameters;
import org.apache.kafka.streams.kstream.Windowed;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.QueryableStoreTypes;
import org.apache.kafka.streams.state.ReadOnlyKeyValueStore;
import org.apache.kafka.streams.state.ReadOnlyWindowStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.config.StreamsBuilderFactoryBean;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Reads the Kafka Streams state stores (interactive queries) to build the dashboard payload. */
@Service
public class AnalyticsQueryService {

    private final StreamsBuilderFactoryBean streamsFactory;

    @Value("${analytics.window-seconds:60}")
    private int windowSeconds;

    public AnalyticsQueryService(StreamsBuilderFactoryBean streamsFactory) {
        this.streamsFactory = streamsFactory;
    }

    /**
     * @param minutes how far back the per-window indicators go
     */
    public AnalyticsSummary summary(int minutes) {
        KafkaStreams streams = streamsFactory.getKafkaStreams();
        String state = streams == null ? "NOT_STARTED" : streams.state().name();
        List<AccountStats> accounts = new ArrayList<>();
        List<WindowStats> windows = new ArrayList<>();

        if (streams != null && streams.state() == KafkaStreams.State.RUNNING) {
            try {
                readTotals(streams, accounts);
                readWindows(streams, windows, Duration.ofMinutes(Math.max(1, minutes)));
            } catch (RuntimeException e) {
                // Stores are briefly unavailable while Kafka Streams rebalances: report an empty snapshot.
                state = "REBALANCING";
                accounts.clear();
                windows.clear();
            }
        }

        accounts.sort(Comparator.comparingLong(AccountStats::getLastOperationAt).reversed());
        windows.sort(Comparator.comparingLong(WindowStats::windowStart).reversed()
                .thenComparing(WindowStats::accountId));

        return new AnalyticsSummary(
                state,
                System.currentTimeMillis(),
                windowSeconds,
                accounts.stream().mapToLong(AccountStats::getOperationCount).sum(),
                accounts.stream().mapToDouble(AccountStats::getTotalDebits).sum(),
                accounts.stream().mapToDouble(AccountStats::getTotalCredits).sum(),
                accounts,
                windows);
    }

    private void readTotals(KafkaStreams streams, List<AccountStats> target) {
        ReadOnlyKeyValueStore<String, AccountStats> store = streams.store(StoreQueryParameters.fromNameAndType(
                OperationsTopology.TOTALS_STORE, QueryableStoreTypes.<String, AccountStats>keyValueStore()));
        try (KeyValueIterator<String, AccountStats> iterator = store.all()) {
            while (iterator.hasNext()) {
                KeyValue<String, AccountStats> entry = iterator.next();
                if (entry.value != null) {
                    target.add(entry.value);
                }
            }
        }
    }

    private void readWindows(KafkaStreams streams, List<WindowStats> target, Duration lookBack) {
        ReadOnlyWindowStore<String, AccountStats> store = streams.store(StoreQueryParameters.fromNameAndType(
                OperationsTopology.WINDOWS_STORE, QueryableStoreTypes.<String, AccountStats>windowStore()));
        Instant now = Instant.now();
        try (KeyValueIterator<Windowed<String>, AccountStats> iterator = store.fetchAll(now.minus(lookBack), now)) {
            while (iterator.hasNext()) {
                KeyValue<Windowed<String>, AccountStats> entry = iterator.next();
                if (entry.value == null) {
                    continue;
                }
                target.add(new WindowStats(
                        entry.key.key(),
                        entry.key.window().start(),
                        entry.key.window().end(),
                        entry.value.getOperationCount(),
                        entry.value.getTotalDebits(),
                        entry.value.getTotalCredits()));
            }
        }
    }
}
