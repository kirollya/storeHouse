package rsatu.com.storehouse7248.dto;

import rsatu.com.storehouse7248.model.Batch;
import rsatu.com.storehouse7248.model.BatchStatus;

import java.time.Instant;

public record BatchResponse(
        Long id,
        String productName,
        int quantity,
        Instant receivedAt,
        Instant expiresAt,
        BatchStatus status
) {
    public static BatchResponse from(Batch batch) {
        return new BatchResponse(
                batch.getId(),
                batch.getProductName(),
                batch.getQuantity(),
                batch.getReceivedAt(),
                batch.getExpiresAt(),
                batch.getStatus()
        );
    }
}
