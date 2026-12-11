package io.github.Samu7173.payment_service.domain.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class Payment {
    private final UUID id;
    private final UUID sourceAccountId;
    private final UUID destinationAccountId;
    private final BigDecimal amount;
    private final String currency;
    private final String description;
    private PaymentStatus status;
    private final OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public Payment(UUID sourceAccountId, UUID destinationAccountId, BigDecimal amount, String description) {
        validate(sourceAccountId, destinationAccountId, amount);

        this.id = UUID.randomUUID();
        this.sourceAccountId = sourceAccountId;
        this.destinationAccountId = destinationAccountId;
        this.amount = amount;
        this.description = description;
        this.currency = "EUR";
        this.status = PaymentStatus.PENDING;
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    private Payment(UUID id, UUID sourceAccountId, UUID destinationAccountId, BigDecimal amount, String currency,
                    String description, PaymentStatus status, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        this.id = id;
        this.sourceAccountId = sourceAccountId;
        this.destinationAccountId = destinationAccountId;
        this.amount = amount;
        this.currency = currency;
        this.description = description;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /**
     * Rebuilds an existing payment from stored state. Unlike the public constructor, it generates nothing:
     * id, status and timestamps are kept exactly as given. The creation invariants are still checked.
     */
    public static Payment restore(UUID id, UUID sourceAccountId, UUID destinationAccountId, BigDecimal amount,
                                  String currency, String description, PaymentStatus status,
                                  OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        if (id == null) {
            throw new IllegalArgumentException("id cannot be null");
        }
        validate(sourceAccountId, destinationAccountId, amount);
        if (currency == null) {
            throw new IllegalArgumentException("currency cannot be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("status cannot be null");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt cannot be null");
        }
        if (updatedAt == null) {
            throw new IllegalArgumentException("updatedAt cannot be null");
        }
        return new Payment(id, sourceAccountId, destinationAccountId, amount, currency, description, status,
                createdAt, updatedAt);
    }

    private static void validate(UUID sourceAccountId, UUID destinationAccountId, BigDecimal amount) {
        if (sourceAccountId == null) {
            throw new IllegalArgumentException("sourceAccountId cannot be null");
        }
        if (destinationAccountId == null) {
            throw new IllegalArgumentException("destinationAccountId cannot be null");
        }
        if (amount == null) {
            throw new IllegalArgumentException("amount cannot be null");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }
        if (amount.scale() > 2) {
            throw new IllegalArgumentException("amount must have at most two decimal places");
        }
        if (sourceAccountId.equals(destinationAccountId)) {
            throw new IllegalArgumentException("sourceAccountId and destinationAccountId must be different");
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getSourceAccountId() {
        return sourceAccountId;
    }

    public UUID getDestinationAccountId() {
        return destinationAccountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getDescription() {
        return description;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
