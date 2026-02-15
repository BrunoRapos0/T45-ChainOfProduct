package pt.tecnico.ChainOfProduct.groupserver.dto;

import java.util.List;

public class CreateGroupRequestDTO {
    
    private String groupName;
    private String owner;
    private List<String> members;
    private List<String> grantTransactionAccesses;
    
    public CreateGroupRequestDTO() {}
    
    public CreateGroupRequestDTO(String groupName, String owner, List<String> members, List<String> grantTransactionAccesses) {
        this.groupName = groupName;
        this.owner = owner;
        this.members = members;
        this.grantTransactionAccesses = grantTransactionAccesses;
    }
    
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }
    
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }

    public List<String> getMembers() { return members; }
    public void setMembers(List<String> members) { this.members = members; }

    public List<String> getGrantTransactionAccesses() { return grantTransactionAccesses; }
    public void setGrantTransactionAccesses(List<String> grantTransactionAccesses) { this.grantTransactionAccesses = grantTransactionAccesses; }
}
