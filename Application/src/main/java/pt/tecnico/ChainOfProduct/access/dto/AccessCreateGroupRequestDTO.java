package pt.tecnico.ChainOfProduct.access.dto;

import java.util.List;

/**
 * DTO for creating a new group via Transaction Server.
 */
public class AccessCreateGroupRequestDTO {
    private String groupName;
    private List<String> members;

    public String getGroupName() {
        return groupName;
    }
    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }
    public List<String> getMembers() {
        return members;
    }
    public void setMembers(List<String> members) {
        this.members = members;
    }
}
