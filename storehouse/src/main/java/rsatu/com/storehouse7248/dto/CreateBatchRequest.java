package rsatu.com.storehouse7248.dto;

public class CreateBatchRequest {
    private String productName;
    private int quantity;
    private Long ttlSeconds;

    public CreateBatchRequest() {
    }

    public CreateBatchRequest(String productName, int quantity) {
        this(productName, quantity, null);
    }

    public CreateBatchRequest(String productName, int quantity, Long ttlSeconds) {
        this.productName = productName;
        this.quantity = quantity;
        this.ttlSeconds = ttlSeconds;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public Long getTtlSeconds() {
        return ttlSeconds;
    }

    public void setTtlSeconds(Long ttlSeconds) {
        this.ttlSeconds = ttlSeconds;
    }
}
