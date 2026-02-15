package pt.tecnico.ChainOfProduct.access.dto;

import java.util.List;

public class AccessRevokeGroupTransactionAccessDTO {
    private String groupName;
    private String transactionID;

    public AccessRevokeGroupTransactionAccessDTO(String groupName, Long transactionID) {
        this.groupName = groupName;
        this.transactionID = Long.toString(transactionID);
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }
    public String getTransactionID() {
        return transactionID;
    }
    public void setTransactionID(String transactionID) {
        this.transactionID = transactionID;
    }
}
