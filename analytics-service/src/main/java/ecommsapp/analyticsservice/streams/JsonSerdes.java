package ecommsapp.analyticsservice.streams;

import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.serialization.Serializer;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Minimal JSON serdes for the values handled by the topology. */
public final class JsonSerdes {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private JsonSerdes() {
    }

    public static <T> Serde<T> of(Class<T> type) {
        Serializer<T> serializer = (topic, data) -> data == null ? null : MAPPER.writeValueAsBytes(data);
        Deserializer<T> deserializer = (topic, bytes) -> bytes == null ? null : MAPPER.readValue(bytes, type);
        return Serdes.serdeFrom(serializer, deserializer);
    }

    /** @return the parsed value, or null when the payload is not valid JSON for this type */
    public static <T> T parseOrNull(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readValue(json, type);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
