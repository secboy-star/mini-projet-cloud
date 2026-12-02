package ma.ensa.presence;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import javax.sql.DataSource;
import org.apache.kafka.clients.consumer.ConsumerRecord;

record AttendanceNotificationHandler(DataSource dataSource, ObjectMapper json) {
    String process(ConsumerRecord<String, String> record) throws Exception {
        if (!"attendance.finalized".equals(record.topic())) throw new IllegalArgumentException("Invalid topic");
        var body = json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).readTree(record.value());
        var version = body.path("exportVersion");
        var session = PhotoUploadedEvent.readId(body, "sessionId");
        if (!body.path("schemaVersion").equals(json.getNodeFactory().numberNode(1)) || !version.isInt() || version.intValue() < 1
                || !session.toString().equals(record.key())) throw new IllegalArgumentException("Invalid finalization message");
        try (var connection = dataSource.getConnection();
             var query = connection.prepareStatement("SELECT record_attendance_notification(?, ?, ?, ?)")) {
            query.setObject(1, PhotoUploadedEvent.readId(body, "eventId"));
            query.setObject(2, session);
            query.setObject(3, PhotoUploadedEvent.readId(body, "correlationId"));
            query.setInt(4, version.intValue());
            var rows = query.executeQuery();
            rows.next();
            return rows.getString(1);
        }
    }
}
