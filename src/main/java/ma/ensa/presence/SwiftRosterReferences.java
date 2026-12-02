package ma.ensa.presence;

import java.io.IOException;
import java.net.URI;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

final class SwiftRosterReferences {
    record ReferenceImage(String studentId, byte[] bytes) {}

    private final SwiftPhotoStore store = new SwiftPhotoStore();
    private final OfficialRosterRepository roster = new OfficialRosterRepository();

    List<ReferenceImage> download(DataSource dataSource, UUID sessionId, URI container, String token)
            throws SQLException, IOException, InterruptedException {
        List<OfficialRosterRepository.ReferencePhoto> keys;
        try (var connection = dataSource.getConnection()) {
            keys = roster.findReferencePhotos(connection, sessionId);
        }
        var images = new ArrayList<ReferenceImage>();
        for (var key : keys) {
            images.add(new ReferenceImage(key.studentId(), store.download(container, token, key.swiftObjectKey())));
        }
        return images;
    }
}
