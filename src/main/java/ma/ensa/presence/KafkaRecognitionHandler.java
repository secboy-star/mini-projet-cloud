package ma.ensa.presence;

import java.util.List;
import ma.ensa.presence.KafkaRecognitionResultPublisher.Candidate;
import ma.ensa.presence.SwiftRosterReferences.ReferenceImage;

record KafkaRecognitionHandler(Inference inference, KafkaRecognitionResultPublisher publisher, String modelVersion)
        implements SwiftRecognitionInput.Recognizer {
    @FunctionalInterface
    interface Inference {
        List<Candidate> recognize(byte[] photo, List<ReferenceImage> references) throws Exception;
    }

    @Override
    public void recognize(PhotoUploadedEvent event, byte[] photo, List<ReferenceImage> references) throws Exception {
        var candidates = inference.recognize(photo, references);
        publisher.publish(event, modelVersion, candidates);
    }
}
