package pt.tecnico.ChainOfProduct.groupserver.dto;

import java.util.List;

/**
 * DTO representing the details of a group.
 * 
 * Used for requests to get group information.
 */
public class GroupDetailsResponseDTO {
    
    private String name;
    private String owner;
    private List<String> members;
    private List<String> grantTransactionAccesses;

    public GroupDetailsResponseDTO() {}

    public GroupDetailsResponseDTO(String name, String owner, List<String> members, List<String> grantTransactionAccesses) {
        this.name = name;
        this.owner = owner;
        this.members = members;
        this.grantTransactionAccesses = grantTransactionAccesses;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    
    public List<String> getMembers() { return members; }
    public void setMembers(List<String> members) { this.members = members; }
    
    public List<String> getGrantTransactionAccesses() { return grantTransactionAccesses; }
    public void setGrantTransactionAccesses(List<String> grantTransactionAccesses) { this.grantTransactionAccesses = grantTransactionAccesses; }
}
