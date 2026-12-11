package io.github.Samu7173.payment_service.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.github.Samu7173.payment_service.generated.model.CreatePaymentRequest;
import io.github.Samu7173.payment_service.generated.model.PaymentResponse;
import io.github.Samu7173.payment_service.infrastructure.persistence.PaymentRepositoryAdapter;
import io.github.Samu7173.payment_service.infrastructure.persistence.SpringDataPaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@EmbeddedKafka(partitions = 1, bootstrapServersProperty = "spring.kafka.bootstrap-servers")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class PaymentsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Autowired
    private PaymentRepositoryAdapter paymentRepositoryAdapter;

    @Autowired
    private SpringDataPaymentRepository springDataPaymentRepository;

    @Test
    void createPaymentWithValidDataReturns201AndAllFieldsCorrect() throws Exception {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.50");
        String description = "Test payment";

        CreatePaymentRequest request = new CreatePaymentRequest(
                sourceAccountId,
                destinationAccountId,
                amount
        );
        request.setDescription(description);

        MvcResult result = mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.sourceAccountId").value(sourceAccountId.toString()))
                .andExpect(jsonPath("$.destinationAccountId").value(destinationAccountId.toString()))
                .andExpect(jsonPath("$.amount").value(amount.doubleValue()))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.description").value(description))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andReturn();

        String responseContent = result.getResponse().getContentAsString();
        PaymentResponse response = objectMapper.readValue(responseContent, PaymentResponse.class);

        assertNotNull(response.getId());
        assertEquals(sourceAccountId, response.getSourceAccountId());
        assertEquals(destinationAccountId, response.getDestinationAccountId());
        assertEquals(amount, response.getAmount());
        assertEquals("EUR", response.getCurrency().getValue());
        assertEquals(description, response.getDescription());
        assertEquals("PENDING", response.getStatus().getValue());
        assertNotNull(response.getCreatedAt());
        assertNotNull(response.getUpdatedAt());
        assertEquals(response.getCreatedAt(), response.getUpdatedAt());
    }

    @Test
    void createPaymentWithoutDescriptionReturns201AndNullDescription() throws Exception {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("50.00");

        CreatePaymentRequest request = new CreatePaymentRequest(
                sourceAccountId,
                destinationAccountId,
                amount
        );

        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.sourceAccountId").value(sourceAccountId.toString()))
                .andExpect(jsonPath("$.destinationAccountId").value(destinationAccountId.toString()))
                .andExpect(jsonPath("$.amount").value(amount.doubleValue()))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.description").isEmpty())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists());
    }

    @Test
    @DirtiesContext
    void createPaymentWithNegativeAmountReturns400() throws Exception {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("-10.00");

        CreatePaymentRequest request = new CreatePaymentRequest(
                sourceAccountId,
                destinationAccountId,
                amount
        );

        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DirtiesContext
    void createPaymentWithSameSourceAndDestinationAccountsReturns400() throws Exception {
        UUID sameAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.00");

        CreatePaymentRequest request = new CreatePaymentRequest(
                sameAccountId,
                sameAccountId,
                amount
        );

        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createPaymentPersistsToDatabase() throws Exception {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("75.25");
        String description = "Persistence test";

        CreatePaymentRequest request = new CreatePaymentRequest(
                sourceAccountId,
                destinationAccountId,
                amount
        );
        request.setDescription(description);

        MvcResult result = mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        String responseContent = result.getResponse().getContentAsString();
        PaymentResponse response = objectMapper.readValue(responseContent, PaymentResponse.class);

        var persistedPayment = paymentRepositoryAdapter.findById(response.getId());

        assertTrue(persistedPayment.isPresent());
        assertEquals(response.getId(), persistedPayment.get().getId());
        assertEquals(sourceAccountId, persistedPayment.get().getSourceAccountId());
        assertEquals(destinationAccountId, persistedPayment.get().getDestinationAccountId());
        assertEquals(amount, persistedPayment.get().getAmount());
        assertEquals("EUR", persistedPayment.get().getCurrency());
        assertEquals(description, persistedPayment.get().getDescription());
        assertEquals("PENDING", persistedPayment.get().getStatus().name());
        assertNotNull(persistedPayment.get().getCreatedAt());
        assertNotNull(persistedPayment.get().getUpdatedAt());
    }

    @Test
    @DirtiesContext
    void createPaymentWithNegativeAmountDoesNotPersistToDatabase() throws Exception {
        UUID sourceAccountId = UUID.randomUUID();
        UUID destinationAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("-50.00");

        CreatePaymentRequest request = new CreatePaymentRequest(
                sourceAccountId,
                destinationAccountId,
                amount
        );

        long countBefore = springDataPaymentRepository.count();

        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        long countAfter = springDataPaymentRepository.count();

        assertEquals(countBefore, countAfter);
    }

    @Test
    @DirtiesContext
    void createPaymentWithSameAccountsDoesNotPersistToDatabase() throws Exception {
        UUID sameAccountId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.00");

        CreatePaymentRequest request = new CreatePaymentRequest(
                sameAccountId,
                sameAccountId,
                amount
        );

        long countBefore = springDataPaymentRepository.count();

        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        long countAfter = springDataPaymentRepository.count();

        assertEquals(countBefore, countAfter);
    }
}
