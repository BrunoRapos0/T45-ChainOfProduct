package pt.tecnico.ChainOfProduct.groupserver.dto;

/**
 * DTO for adding a member to a group.
 */
public class AddMemberRequestDTO {
    
    private String member;
    
    public AddMemberRequestDTO() {}
    
    public AddMemberRequestDTO(String member) {
        this.member = member;
    }

    public String getMember() { return member; }
    public void setMember(String member) { this.member = member; }
}
