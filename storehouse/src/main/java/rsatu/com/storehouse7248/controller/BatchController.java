package rsatu.com.storehouse7248.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import rsatu.com.storehouse7248.dto.BatchResponse;
import rsatu.com.storehouse7248.dto.CreateBatchRequest;
import rsatu.com.storehouse7248.model.Batch;
import rsatu.com.storehouse7248.service.StorehouseService;

import java.util.List;

@RestController
@RequestMapping("/batches")
public class BatchController {

    private final StorehouseService storehouseService;

    public BatchController(StorehouseService storehouseService) {
        this.storehouseService = storehouseService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BatchResponse createBatch(@RequestBody CreateBatchRequest request) {
        Batch batch = storehouseService.addBatch(
                request.getProductName(),
                request.getQuantity(),
                request.getTtlSeconds()
        );
        return BatchResponse.from(batch);
    }

    @GetMapping("/{id}")
    public BatchResponse getBatch(@PathVariable Long id) {
        return BatchResponse.from(storehouseService.getBatch(id));
    }

    @GetMapping
    public List<BatchResponse> getBatches(@RequestParam(required = false) String productName) {
        return storehouseService.getBatches(productName).stream()
                .map(BatchResponse::from)
                .toList();
    }

    @PostMapping("/{id}/sell")
    public BatchResponse sell(@PathVariable Long id, @RequestParam int quantity) {
        return BatchResponse.from(storehouseService.sell(id, quantity));
    }

    @PostMapping("/expire-check")
    public int expireCheck() {
        return storehouseService.expireOutdated();
    }
}
