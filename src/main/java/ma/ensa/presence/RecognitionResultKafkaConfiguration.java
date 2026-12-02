package ma.ensa.presence;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class RecognitionResultKafkaConfiguration {
    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "presence.kafka.recognition-results-enabled", havingValue = "true")
    Consumer<String, String> recognitionResultConsumer(
            @Value("${presence.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${presence.kafka.recognition-results-group:presence-recognition-results}") String group) {
        return createConsumer(bootstrapServers, group, "recognition.completed");
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "presence.kafka.notifications-enabled", havingValue = "true")
    Consumer<String, String> attendanceNotificationConsumer(
            @Value("${presence.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${presence.kafka.notifications-group:presence-attendance-notifications}") String group) {
        return createConsumer(bootstrapServers, group, "attendance.finalized");
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "presence.kafka.photo-recognition-enabled", havingValue = "true")
    Consumer<String, String> photoRecognitionConsumer(
            @Value("${presence.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${presence.kafka.photo-recognition-group:presence-photo-recognition}") String group) {
        return createConsumer(bootstrapServers, group, "photo.uploaded");
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "presence.kafka.photo-recognition-enabled", havingValue = "true")
    AutoCloseable photoRecognitionPolling(@Qualifier("photoRecognitionConsumer") Consumer<String, String> consumer,
            ObjectMapper json, SwiftRecognitionInput.Recognizer recognizer,
            @Value("${presence.swift.container-url}") String container, @Value("${presence.swift.token}") String token,
            @Value("${presence.swift.reference-container-url:${presence.swift.container-url}}") String referenceContainer,
            @Value("${presence.postgres.url}") String url, @Value("${presence.postgres.user:}") String user,
            @Value("${presence.postgres.password:}") String password) {
        var input = new SwiftRecognitionInput(URI.create(container), URI.create(referenceContainer), token,
                dataSource(url, user, password), recognizer);
        var listener = new PhotoUploadConsumer(consumer, json);
        return schedulePolling(() -> listener.pollOnce(Duration.ofMillis(500), input), "Photo recognition");
    }

    private Consumer<String, String> createConsumer(String bootstrapServers, String group, String topic) {
        var consumer = new KafkaConsumer<>(Map.of(
                "bootstrap.servers", bootstrapServers,
                "group.id", group,
                "enable.auto.commit", false, "auto.offset.reset", "earliest",
                "default.api.timeout.ms", 5000, "max.poll.records", 10),
                new StringDeserializer(), new StringDeserializer());
        consumer.subscribe(List.of(topic));
        return consumer;
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "presence.kafka.recognition-results-enabled", havingValue = "true")
    AutoCloseable recognitionResultPolling(@Qualifier("recognitionResultConsumer") Consumer<String, String> recognitionResultConsumer,
            ObjectMapper json,
            @Value("${presence.postgres.url}") String url, @Value("${presence.postgres.user:}") String user,
            @Value("${presence.postgres.password:}") String password) {
        var handler = new RecognitionResultHandler(dataSource(url, user, password), json);
        return schedulePolling(() -> PhotoUploadConsumer.pollRecognitionResults(
                recognitionResultConsumer, Duration.ofMillis(500), handler), "Recognition result");
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "presence.kafka.notifications-enabled", havingValue = "true")
    AutoCloseable attendanceNotificationPolling(
            @Qualifier("attendanceNotificationConsumer") Consumer<String, String> consumer, ObjectMapper json,
            @Value("${presence.postgres.url}") String url, @Value("${presence.postgres.user:}") String user,
            @Value("${presence.postgres.password:}") String password) {
        var handler = new AttendanceNotificationHandler(dataSource(url, user, password), json);
        return schedulePolling(() -> PhotoUploadConsumer.pollNotifications(
                consumer, Duration.ofMillis(500), handler), "Attendance notification");
    }

    private static PGSimpleDataSource dataSource(String url, String user, String password) {
        var dataSource = new PGSimpleDataSource();
        dataSource.setURL(url);
        dataSource.setUser(user);
        dataSource.setPassword(password);
        dataSource.setSocketTimeout(5);
        return dataSource;
    }

    private interface Poll {
        void run() throws Exception;
    }

    private AutoCloseable schedulePolling(Poll poll, String label) {
        var scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                poll.run();
            } catch (Exception failure) {
                System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                        "{0} intake failed ({1})", label, failure.getClass().getSimpleName());
            }
        }, 0, 1, TimeUnit.SECONDS);
        return () -> {
            scheduler.shutdown();
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) scheduler.shutdownNow();
        };
    }
}
