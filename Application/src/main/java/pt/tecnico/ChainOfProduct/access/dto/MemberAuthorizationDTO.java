package pt.tecnico.ChainOfProduct.access.dto;

public class MemberAuthorizationDTO {
    private String txId;
    private String sharedWith; 
    private String wrappingBy;
    private String wrappedKey;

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
