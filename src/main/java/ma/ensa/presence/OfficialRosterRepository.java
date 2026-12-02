package ma.ensa.presence;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class OfficialRosterRepository {
    record ReferencePhoto(String studentId, UUID swiftObjectKey) {}

    List<ReferencePhoto> findReferencePhotos(Connection connection, UUID sessionId) throws SQLException {
        String sql = """
                SELECT p.student_id, p.swift_object_key FROM official_roster_reference p
                JOIN official_roster_entry e USING (module_code, version, student_id)
                JOIN attendance_session s ON s.module_code = p.module_code AND s.roster_version = p.version
                WHERE s.session_id = ? ORDER BY e.list_position
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, sessionId);
            try (var rows = statement.executeQuery()) {
                var photos = new ArrayList<ReferencePhoto>();
                while (rows.next()) {
                    photos.add(new ReferencePhoto(rows.getString(1), rows.getObject(2, UUID.class)));
                }
                return photos;
            }
        }
    }

    Optional<List<String>> findStudentIds(Connection connection, String moduleCode, int version) throws SQLException {
        String sql = """
                SELECT e.student_id FROM official_roster r
                LEFT JOIN official_roster_entry e USING (module_code, version)
                WHERE r.module_code = ? AND r.version = ? ORDER BY e.list_position
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, moduleCode);
            statement.setInt(2, version);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                var studentIds = new ArrayList<String>();
                do {
                    String id = rows.getString(1);
                    if (id != null) studentIds.add(id);
                } while (rows.next());
                return Optional.of(studentIds);
            }
        }
    }
}
