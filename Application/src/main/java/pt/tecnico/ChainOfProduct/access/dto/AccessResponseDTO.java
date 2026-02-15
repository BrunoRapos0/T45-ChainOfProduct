package pt.tecnico.ChainOfProduct.access.dto;

public class AccessResponseDTO {
    
    private Long id;
    private String txId;
    private String sharedWith;
    private String wrappingBy;
    private String wrappedKey;
    
    // Default constructor
    public AccessResponseDTO() {
    }
    
    // Constructor with all fields
    public AccessResponseDTO(Long id, String txId, String sharedWith, String wrappingBy, String wrappedKey) {
        this.id = id;
        this.txId = txId;
        this.sharedWith = sharedWith;
        this.wrappingBy = wrappingBy;
        this.wrappedKey = wrappedKey;
    }
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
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
