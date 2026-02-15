package pt.tecnico.ChainOfProduct.groupserver.dto;

import java.util.List;

public class CreateGroupRequestDTO {
    
    private String groupName;
    private List<String> members;
    private String owner;
    
    public CreateGroupRequestDTO(String groupName, String owner, List<String> members) {
        this.groupName = groupName;
        this.owner = owner;
        this.members = members;
    }
    
    // Getters and Setters
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }

    public List<String> getMembers() { return members; }
    public void setMembers(List<String> members) { this.members = members; }

    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
}
