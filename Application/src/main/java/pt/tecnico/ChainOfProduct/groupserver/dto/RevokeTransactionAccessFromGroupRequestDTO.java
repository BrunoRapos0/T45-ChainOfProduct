package pt.tecnico.ChainOfProduct.groupserver.dto;

import java.util.List;

public class RevokeTransactionAccessFromGroupRequestDTO {
    
    private String groupName;
    private String txId;

    public RevokeTransactionAccessFromGroupRequestDTO(String groupName, String txId) {
        this.groupName = groupName;
        this.txId = txId;
    }
    
    // Getters and Setters
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }

    public String getTxId() { return txId; }
    public void setTxId(String txId) { this.txId = txId; }
}
