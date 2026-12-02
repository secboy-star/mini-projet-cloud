package ma.ensa.presence;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import ma.ensa.presence.KafkaRecognitionResultPublisher.Candidate;
import ma.ensa.presence.SwiftRosterReferences.ReferenceImage;

record HttpRecognitionInference(URI endpoint, ObjectMapper json) implements KafkaRecognitionHandler.Inference {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    @Override
    public List<Candidate> recognize(byte[] photo, List<ReferenceImage> references) throws Exception {
        var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(Map.of(
                        "photo", photo, "references", references)))).build();
        var response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) throw new IOException("Inference HTTP status " + response.statusCode());
        return List.of(json.readerFor(Candidate[].class).with(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
                DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .<Candidate[]>readValue(response.body()));
    }
}
