package pt.tecnico.ChainOfProduct.groupserver.dto;

/**
 * DTO for granting transaction access to a group.
 */
public class GrantAccessRequestDTO {
    
    private String txId;
    
    public GrantAccessRequestDTO() {}
    
    public GrantAccessRequestDTO(String txId) {
        this.txId = txId;
    }
    
    public String getTxId() { return txId; }
    public void setTxId(String txId) { this.txId = txId; }
}
