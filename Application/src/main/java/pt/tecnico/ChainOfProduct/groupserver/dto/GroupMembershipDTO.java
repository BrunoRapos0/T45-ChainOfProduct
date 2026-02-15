package pt.tecnico.ChainOfProduct.groupserver.dto;

import java.util.List;

public class GroupMembershipDTO {
    
    private String groupId;
    private String name;
    private List<String> members; // List of CNs
    
    public GroupMembershipDTO() {}
    
    public GroupMembershipDTO(String groupId, String name, List<String> members) {
        this.groupId = groupId;
    }
    public GroupMembershipDTO(String name, List<String> members) {
        this.name = name;
        this.members = members;
    }
    
    public String getGroupId() { return groupId; }
    public void setGroupId(String groupId) { this.groupId = groupId; }
    

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public List<String> getMembers() { return members; }
    public void setMembers(List<String> members) { this.members = members; }

}