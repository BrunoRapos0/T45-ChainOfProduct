package pt.tecnico.ChainOfProduct.groupserver.dto;

/**
 * DTO for removing a member from a group.
 */
public class RemoveMemberRequestDTO {
    
    private String memberCN;
    
    public RemoveMemberRequestDTO() {}
    
    public RemoveMemberRequestDTO(String memberCN) {
        this.memberCN = memberCN;
    }
    
    public String getMemberCN() { return memberCN; }
    public void setMemberCN(String memberCN) { this.memberCN = memberCN; }
}
