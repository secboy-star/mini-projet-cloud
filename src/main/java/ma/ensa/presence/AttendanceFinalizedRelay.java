package ma.ensa.presence;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

final class AttendanceFinalizedRelay {
    // The caller commits on success and rolls back on failure.
    boolean publishNext(Connection connection, KafkaAttendanceFinalizedPublisher publisher) throws Exception {
        if (connection.getAutoCommit()) throw new SQLException("An outbox transaction is required");
        String next = """
                SELECT event_id, session_id, correlation_id, export_version
                FROM attendance_finalized_outbox WHERE published_at IS NULL
                ORDER BY created_at, event_id LIMIT 1 FOR UPDATE SKIP LOCKED
                """;
        try (var query = connection.prepareStatement(next); var rows = query.executeQuery()) {
            if (!rows.next()) return false;
            UUID eventId = rows.getObject("event_id", UUID.class);
            publisher.publish(eventId, rows.getObject("session_id", UUID.class),
                    rows.getObject("correlation_id", UUID.class), rows.getInt("export_version"));
            try (var update = connection.prepareStatement(
                    "UPDATE attendance_finalized_outbox SET published_at = clock_timestamp() WHERE event_id = ?")) {
                update.setObject(1, eventId);
                if (update.executeUpdate() != 1) throw new SQLException("Could not acknowledge the finalization event");
            }
            return true;
        }
    }
}
