package ma.ensa.presence;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;

final class KafkaAttendanceFinalizedPublisher {
    private final Producer<String, String> producer;
    private final ObjectMapper json;

    KafkaAttendanceFinalizedPublisher(Producer<String, String> producer, ObjectMapper json) {
        this.producer = producer;
        this.json = json;
    }

    void publish(UUID eventId, UUID sessionId, UUID correlationId, int exportVersion) throws Exception {
        String value = json.writeValueAsString(Map.of("schemaVersion", 1, "eventId", eventId,
                "sessionId", sessionId, "correlationId", correlationId, "exportVersion", exportVersion));
        producer.send(new ProducerRecord<>("attendance.finalized", sessionId.toString(), value)).get();
    }
}
