package ma.ensa.presence;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.Map;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class PhotoUploadKafkaConfiguration {
    @Bean
    @ConditionalOnProperty(name = "presence.recognition.endpoint")
    HttpRecognitionInference httpRecognitionInference(
            @Value("${presence.recognition.endpoint}") String endpoint, ObjectMapper json) {
        URI uri = URI.create(endpoint);
        String scheme = uri.getScheme();
        if (uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null
                || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("A valid HTTP(S) recognition endpoint is required");
        }
        return new HttpRecognitionInference(uri, json);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnExpression("${presence.kafka.enabled:false} or "
            + "(${presence.kafka.photo-recognition-enabled:false} and ${presence.recognition.publish-results:false})")
    Producer<String, String> photoUploadProducer(
            @Value("${presence.kafka.bootstrap-servers}") String bootstrapServers) {
        return new KafkaProducer<>(Map.of(
                "bootstrap.servers", bootstrapServers,
                "acks", "all", "max.block.ms", 5000, "delivery.timeout.ms", 15000,
                "request.timeout.ms", 5000), new StringSerializer(), new StringSerializer());
    }

    @Bean
    @ConditionalOnProperty(name = "presence.kafka.enabled", havingValue = "true")
    KafkaPhotoUploadPublisher photoUploadPublisher(Producer<String, String> producer, ObjectMapper json) {
        return new KafkaPhotoUploadPublisher(producer, json);
    }

    @Bean
    @ConditionalOnProperty(name = "presence.kafka.enabled", havingValue = "true")
    KafkaAttendanceFinalizedPublisher attendanceFinalizedPublisher(Producer<String, String> producer, ObjectMapper json) {
        return new KafkaAttendanceFinalizedPublisher(producer, json);
    }

    @Bean
    @ConditionalOnProperty(name = {"presence.kafka.photo-recognition-enabled", "presence.recognition.publish-results"},
            havingValue = "true")
    KafkaRecognitionHandler kafkaRecognitionHandler(KafkaRecognitionHandler.Inference inference,
            Producer<String, String> producer, ObjectMapper json,
            @Value("${presence.recognition.model-version}") String modelVersion) {
        return new KafkaRecognitionHandler(inference, new KafkaRecognitionResultPublisher(producer, json), modelVersion);
    }
}
