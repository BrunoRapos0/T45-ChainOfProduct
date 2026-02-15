package pt.tecnico.ChainOfProduct.groupserver.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO for returning group information.
 */
public class GroupResponseDTO {
    
    private String name;
    private String owner;
    private List<String> members;
    private List<String> accessibleTransactions;
    
    public GroupResponseDTO() {}
    
    public GroupResponseDTO(String name, String owner, List<String> members, 
                           List<String> accessibleTransactions) {
        this.name = name;
        this.owner = owner;
        this.members = members;
        this.accessibleTransactions = accessibleTransactions;
    }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    
    public List<String> getMembers() { return members; }
    public void setMembers(List<String> members) { this.members = members; }
    
    public List<String> getAccessibleTransactions() { return accessibleTransactions; }
    public void setAccessibleTransactions(List<String> accessibleTransactions) { 
        this.accessibleTransactions = accessibleTransactions; 
    }
}
