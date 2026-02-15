package pt.tecnico.ChainOfProduct.groupserver.dto;

import java.util.List;

public class AddMemberToGroupRequestDTO {
    
    private String groupName;
    private String member;

    public AddMemberToGroupRequestDTO(String groupName, String member) {
        this.groupName = groupName;
        this.member = member;
    }
    
    // Getters and Setters
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }

    public String getMember() { return member; }
    public void setMember(String member) { this.member = member; }
}
