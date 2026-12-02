package rsatu.com.storehouse7248.repository;

import org.springframework.stereotype.Repository;
import rsatu.com.storehouse7248.exception.ConflictException;
import rsatu.com.storehouse7248.exception.NotFoundException;
import rsatu.com.storehouse7248.model.Batch;
import rsatu.com.storehouse7248.model.BatchStatus;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class BatchRepository {

    private final ConcurrentHashMap<Long, Batch> batches = new ConcurrentHashMap<>();
    private final AtomicLong batchSequence = new AtomicLong(0L);

    public Batch save(String productName, int quantity, Duration ttl) {
        long id = batchSequence.incrementAndGet();
        Instant receivedAt = Instant.now();
        Instant expiresAt = receivedAt.plus(ttl);
        Batch batch = new Batch(id, productName, quantity, receivedAt, expiresAt, BatchStatus.ACTIVE);
        batches.put(id, batch);
        return batch;
    }

    public Optional<Batch> findById(Long id) {
        return Optional.ofNullable(batches.get(id));
    }

    public List<Batch> findAll() {
        return List.copyOf(batches.values());
    }

    //Safe
    /*public Batch sell(Long id, int quantity) {
        Batch updated = batches.computeIfPresent(id, (key, batch) -> {
            Instant now = Instant.now();
            if (batch.getStatus() != BatchStatus.ACTIVE) {
                throw new ConflictException("Batch " + id + " is not active (" + batch.getStatus() + ")");
            }
            if (!now.isBefore(batch.getExpiresAt())) {
                throw new ConflictException("Batch " + id + " is expired");
            }
            if (batch.getQuantity() < quantity) {
                throw new ConflictException("Not enough quantity in batch " + id);
            }
            return batch.withSoldQuantity(quantity);
        });
        if (updated == null) {
            throw new NotFoundException("Batch " + id + " not found");
        }
        return updated;
    }*/

    //Unsafe
    public Batch sell(Long id, int quantity) {
        Batch batch = batches.get(id);
        if (batch == null) throw new NotFoundException("Batch " + id + " not found");
        if (batch.getStatus() != BatchStatus.ACTIVE) throw new ConflictException("Batch " + id + " is not active (" + batch.getStatus() + ")");
        if (batch.getQuantity() < quantity) throw new ConflictException("Not enough quantity in batch " + id);
        Batch updated = batch.withSoldQuantity(quantity);
        batches.put(id, updated);          // <-- гонка: read-check-write не атомарны
        return updated;
    }

    public Map<Long, Integer> expireOutdated(Instant now) {
        Map<Long, Integer> expiredQuantities = new LinkedHashMap<>();
        for (Map.Entry<Long, Batch> entry : batches.entrySet()) {
            Batch candidate = entry.getValue();
            if (candidate.getStatus() == BatchStatus.ACTIVE && !now.isBefore(candidate.getExpiresAt())) {
                int[] writtenOff = {-1};
                batches.computeIfPresent(entry.getKey(), (id, current) -> {
                    if (current.getStatus() == BatchStatus.ACTIVE && !now.isBefore(current.getExpiresAt())) {
                        writtenOff[0] = current.getQuantity();
                        return current.expired();
                    }
                    return current;
                });
                if (writtenOff[0] >= 0) {
                    expiredQuantities.put(entry.getKey(), writtenOff[0]);
                }
            }
        }
        return expiredQuantities;
    }
}
