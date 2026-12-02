package rsatu.com.storehouse7248.model;

import java.time.Instant;

public final class Batch {
    private final Long id;
    private final String productName;
    private final int quantity;
    private final Instant receivedAt;
    private final Instant expiresAt;
    private final BatchStatus status;

    public Batch(Long id, String productName, int quantity, Instant receivedAt, Instant expiresAt, BatchStatus status) {
        this.id = id;
        this.productName = productName;
        this.quantity = quantity;
        this.receivedAt = receivedAt;
        this.expiresAt = expiresAt;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public String getProductName() {
        return productName;
    }

    public int getQuantity() {
        return quantity;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public BatchStatus getStatus() {
        return status;
    }

    public Batch withSoldQuantity(int sold) {
        int remaining = quantity - sold;
        BatchStatus nextStatus = remaining == 0 ? BatchStatus.SOLD_OUT : BatchStatus.ACTIVE;
        return new Batch(id, productName, remaining, receivedAt, expiresAt, nextStatus);
    }

    public Batch expired() {
        return new Batch(id, productName, 0, receivedAt, expiresAt, BatchStatus.EXPIRED);
    }
}
