package io.github.Samu7173.payment_service.infrastructure.messaging;

import com.jayway.jsonpath.JsonPath;
import io.github.Samu7173.payment_service.infrastructure.persistence.OutboxEventEntity;
import io.github.Samu7173.payment_service.infrastructure.persistence.SpringDataOutboxEventRepository;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End to end: POST /payments -> outbox row -> relay -> Kafka topic.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EmbeddedKafka(partitions = 1, bootstrapServersProperty = "spring.kafka.bootstrap-servers")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:event-flow;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "payments.outbox.relay.fixed-delay=200"
})
class PaymentCreatedEventFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @Autowired
    private SpringDataOutboxEventRepository outboxEventRepository;

    @Value("${payments.kafka.topics.payment-created}")
    private String topic;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void createPaymentPublishesPaymentCreatedEventToKafka() throws Exception {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        String body = """
                {"sourceAccountId":"%s","destinationAccountId":"%s","amount":150,"description":"Rent"}
                """.formatted(sourceAccountId, destinationAccountId);

        String response = mockMvc.perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String paymentId = JsonPath.read(response, "$.id");

        ConsumerRecord<String, String> record;
        try (Consumer<String, String> consumer = testConsumer()) {
            consumer.subscribe(List.of(topic));
            record = KafkaTestUtils.getSingleRecord(consumer, topic, Duration.ofSeconds(20));
        }

        assertEquals(paymentId, record.key());
        JsonNode event = jsonMapper.readTree(record.value());
        assertEquals("PaymentCreated", event.get("eventType").asString());
        assertEquals(1, event.get("eventVersion").asInt());
        assertEquals(paymentId, event.get("paymentId").asString());
        assertEquals(sourceAccountId.toString(), event.get("sourceAccountId").asString());
        assertEquals(destinationAccountId.toString(), event.get("destinationAccountId").asString());
        assertEquals("150.00", event.get("amount").asString());
        assertEquals("EUR", event.get("currency").asString());
        assertEquals("Rent", event.get("description").asString());
        assertEquals("PENDING", event.get("status").asString());

        UUID eventId = UUID.fromString(event.get("eventId").asString());
        assertNotNull(awaitPublishedAt(eventId), "outbox row must be marked as published");
    }

    private Consumer<String, String> testConsumer() {
        Map<String, Object> props = KafkaTestUtils.consumerProps(embeddedKafka, "event-flow-test", false);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
    }

    /** The relay marks the row right after the send is acknowledged, so poll briefly. */
    private Object awaitPublishedAt(UUID eventId) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (System.nanoTime() < deadline) {
            OutboxEventEntity row = outboxEventRepository.findById(eventId).orElseThrow();
            if (row.getPublishedAt() != null) {
                return row.getPublishedAt();
            }
            Thread.sleep(100);
        }
        return null;
    }
}
