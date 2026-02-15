package pt.tecnico.ChainOfProduct.groupserver.dto;

import java.util.List;

public class GrantTransactionAccessToGroupRequestDTO {
    
    private String txId;

    public GrantTransactionAccessToGroupRequestDTO(String txId) {
        this.txId = txId;
    }
    
    // Getters and Setters
    public String getTxId() { return txId; }
    public void setTxId(String txId) { this.txId = txId; }
}
