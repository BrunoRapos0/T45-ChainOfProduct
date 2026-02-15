package pt.tecnico.ChainOfProduct.access.dto;

public class AccessRequestDTO {
    
    private String txId;
    private String sharedWith;
    private String wrappingBy;
    private String wrappedKey;
    
    // Default constructor
    public AccessRequestDTO() {
    }
    
    // Constructor with all fields
    public AccessRequestDTO(String txId, String sharedWith, String wrappingBy, String wrappedKey) {
        this.txId = txId;
        this.sharedWith = sharedWith;
        this.wrappingBy = wrappingBy;
        this.wrappedKey = wrappedKey;
    }
    
    // Getters and Setters
    public String getTxId() {
        return txId;
    }
    
    public void setTxId(String txId) {
        this.txId = txId;
    }
    
    public String getSharedWith() {
        return sharedWith;
    }
    
    public void setSharedWith(String sharedWith) {
        this.sharedWith = sharedWith;
    }
    
    public String getWrappingBy() {
        return wrappingBy;
    }
    
    public void setWrappingBy(String wrappingBy) {
        this.wrappingBy = wrappingBy;
    }
    
    public String getWrappedKey() {
        return wrappedKey;
    }
    
    public void setWrappedKey(String wrappedKey) {
        this.wrappedKey = wrappedKey;
    }
}
