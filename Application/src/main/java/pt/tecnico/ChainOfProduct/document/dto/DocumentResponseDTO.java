package pt.tecnico.ChainOfProduct.document.dto;

public class DocumentResponseDTO {
    
    private String txId;
    private String buyer;
    private String seller;
    private String iv;
    private String encryptedData;
    private String nonce;
    private String signature;
    private String wrappedKey;
    
    // Default constructor
    public DocumentResponseDTO() {
    }
    
    // Constructor with all fields
    public DocumentResponseDTO(String txId, String buyer, String seller, String iv, String encryptedData, String nonce, String signature, String wrappedKey) {
        this.txId = txId;
        this.buyer = buyer;
        this.seller = seller;
        this.iv = iv;
        this.encryptedData = encryptedData;
        this.nonce = nonce;
        this.signature = signature;
        this.wrappedKey = wrappedKey;
    }
    
    // Getters and Setters
    public String getTxId() {
        return txId;
    }
    
    public void setTxId(String txId) {
        this.txId = txId;
    }
    
    public String getBuyer() {
        return buyer;
    }
    
    public void setBuyer(String buyer) {
        this.buyer = buyer;
    }

    public String getSeller() {
        return seller;
    }
    
    public void setSeller(String seller) {
        this.seller = seller;
    }
    
    public String getIv() {
        return iv;
    }
    
    public void setIv(String iv) {
        this.iv = iv;
    }
    
    public String getEncryptedData() {
        return encryptedData;
    }
    
    public void setEncryptedData(String encryptedData) {
        this.encryptedData = encryptedData;
    }
    
    public String getNonce() {
        return nonce;
    }
    
    public void setNonce(String nonce) {
        this.nonce = nonce;
    }
    
    public String getSignature() {
        return signature;
    }
    
    public void setSignature(String signature) {
        this.signature = signature;
    }

    public String getWrappedKey() {
        return wrappedKey;
    }
    
    public void setWrappedKey(String wrappedKey) {
        this.wrappedKey = wrappedKey;
    }
}
