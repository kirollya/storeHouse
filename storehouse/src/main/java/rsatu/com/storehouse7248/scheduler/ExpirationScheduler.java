package rsatu.com.storehouse7248.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import rsatu.com.storehouse7248.service.StorehouseService;

@Component
public class ExpirationScheduler {

    private final StorehouseService storehouseService;

    public ExpirationScheduler(StorehouseService storehouseService) {
        this.storehouseService = storehouseService;
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 5000)
    public void expireOutdated() {
        storehouseService.expireOutdated();
    }
}
