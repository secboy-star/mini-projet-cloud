package ma.ensa.presence;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import ma.ensa.presence.PhotoUploadOutboxRepository.PendingUpload;

final class PhotoUploadRelay {
    @FunctionalInterface
    interface Publisher {
        // Return only after the broker acknowledges receipt.
        void publish(PendingUpload upload) throws Exception;
    }

    private final PhotoUploadOutboxRepository outbox = new PhotoUploadOutboxRepository();

    boolean publishNextInTransaction(DataSource dataSource, Publisher publisher) throws Exception {
        return inTransaction(dataSource, connection -> publishNext(connection, publisher));
    }

    @FunctionalInterface
    interface Transaction {
        boolean publish(Connection connection) throws Exception;
    }

    static boolean inTransaction(DataSource dataSource, Transaction transaction) throws Exception {
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean published = transaction.publish(connection);
                connection.commit();
                return published;
            } catch (Exception failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    // The caller must commit on success and roll back on failure.
    boolean publishNext(Connection connection, Publisher publisher) throws Exception {
        var pending = outbox.lockNext(connection);
        if (pending.isEmpty()) {
            return false;
        }
        var upload = pending.orElseThrow();
        publisher.publish(upload);
        if (!outbox.markPublished(connection, upload.eventId())) {
            throw new SQLException("Could not acknowledge the locked photo upload event");
        }
        return true;
    }
}
