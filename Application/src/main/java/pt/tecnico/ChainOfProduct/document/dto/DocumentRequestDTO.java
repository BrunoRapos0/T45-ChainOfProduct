package pt.tecnico.ChainOfProduct.document.dto;

public class DocumentRequestDTO {
    
    private String txId;
    private String seller;
    private String buyer;
    private String iv;
    private String encryptedData;
    private String nonce;
    private String signature;
    private String buyerWrappedKey;
    
    // Default constructor
    public DocumentRequestDTO() {
    }
    
    // Constructor with all fields
    public DocumentRequestDTO(String txId, String seller, String buyer, String iv, String encryptedData, String nonce, String signature, String buyerWrappedKey) {
        this.txId = txId;
        this.seller = seller;
        this.buyer = buyer;
        this.iv = iv;
        this.encryptedData = encryptedData;
        this.nonce = nonce;
        this.signature = signature;
        this.buyerWrappedKey = buyerWrappedKey;
    }
    
    // Getters and Setters
    public String getSeller() {
        return seller;
    }

    public String getTxId() {
        return txId;
    }
    
    public void setTxId(String txId) {
        this.txId = txId;
    }
    
    public void setSeller(String seller) {
        this.seller = seller;
    }
    
    public String getBuyer() {
        return buyer;
    }
    
    public void setBuyer(String buyer) {
        this.buyer = buyer;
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
    
    public String getBuyerWrappedKey() {
        return buyerWrappedKey;
    }
    
    public void setBuyerWrappedKey(String buyerWrappedKey) {
        this.buyerWrappedKey = buyerWrappedKey;
    }
}
