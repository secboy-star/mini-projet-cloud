package ma.ensa.presence;

import java.net.URI;
import java.util.List;
import javax.sql.DataSource;

final class SwiftRecognitionInput implements PhotoUploadConsumer.Handler {
    @FunctionalInterface
    interface Recognizer {
        void recognize(PhotoUploadedEvent event, byte[] photo, List<SwiftRosterReferences.ReferenceImage> references)
                throws Exception;
    }

    private final SwiftPhotoStore store = new SwiftPhotoStore();
    private final SwiftRosterReferences rosterReferences = new SwiftRosterReferences();
    private final URI container;
    private final URI referenceContainer;
    private final DataSource dataSource;
    private final String token;
    private final Recognizer recognizer;

    SwiftRecognitionInput(URI container, URI referenceContainer, String token, DataSource dataSource, Recognizer recognizer) {
        this.container = container;
        this.referenceContainer = referenceContainer;
        this.token = token;
        this.dataSource = dataSource;
        this.recognizer = recognizer;
    }

    @Override
    public void process(PhotoUploadedEvent event) throws Exception {
        var references = rosterReferences.download(dataSource, event.sessionId(), referenceContainer, token);
        if (references.isEmpty()) throw new IllegalStateException("No reference images for the session roster");
        byte[] photo = store.download(container, token, event.swiftObjectKey());
        recognizer.recognize(event, photo, references);
    }
}
