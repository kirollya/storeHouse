package rsatu.com.storehouse7248.service;

import org.springframework.stereotype.Service;
import rsatu.com.storehouse7248.exception.NotFoundException;
import rsatu.com.storehouse7248.model.Batch;
import rsatu.com.storehouse7248.model.BatchStatus;
import rsatu.com.storehouse7248.repository.BatchRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class StorehouseService {

    private static final Duration DEFAULT_TTL = Duration.ofHours(1);

    private final BatchRepository batchRepository;

    public StorehouseService(BatchRepository batchRepository) {
        this.batchRepository = batchRepository;
    }

    public Batch addBatch(String productName, int quantity) {
        return addBatch(productName, quantity, DEFAULT_TTL);
    }

    public Batch addBatch(String productName, int quantity, Long ttlSeconds) {
        if (ttlSeconds != null && ttlSeconds < 0) {
            throw new IllegalArgumentException("ttlSeconds must not be negative");
        }
        Duration ttl = ttlSeconds == null ? DEFAULT_TTL : Duration.ofSeconds(ttlSeconds);
        return addBatch(productName, quantity, ttl);
    }

    public Batch addBatch(String productName, int quantity, Duration ttl) {
        if (productName == null || productName.isBlank()) {
            throw new IllegalArgumentException("productName must not be blank");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (ttl == null || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must not be negative");
        }
        return batchRepository.save(productName, quantity, ttl);
    }

    public Batch getBatch(Long id) {
        return batchRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Batch " + id + " not found"));
    }

    public List<Batch> getBatches() {
        return getBatches(null);
    }

    public List<Batch> getBatches(String productName) {
        boolean hasFilter = productName != null && !productName.isBlank();
        return batchRepository.findAll().stream()
                .filter(b -> b.getStatus() == BatchStatus.ACTIVE)
                .filter(b -> !hasFilter || productName.equals(b.getProductName()))
                .toList();
    }

    public Batch sell(Long id, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        return batchRepository.sell(id, quantity);
    }

    public int expireOutdated() {
        return expireOutdatedWithQuantities().size();
    }

    public Map<Long, Integer> expireOutdatedWithQuantities() {
        return batchRepository.expireOutdated(Instant.now());
    }
}
