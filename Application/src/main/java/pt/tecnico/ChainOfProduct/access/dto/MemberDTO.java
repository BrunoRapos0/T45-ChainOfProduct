package pt.tecnico.ChainOfProduct.access.dto;

import java.util.List;

public class MemberDTO {
    private String memberName;
    private List<MemberAuthorizationDTO> memberAuthorizations;

    public String getMemberName() {
        return memberName;
    }
    public void setMemberName(String memberName) {
        this.memberName = memberName;
    }
    public List<MemberAuthorizationDTO> getMemberAuthorizations() {
        return memberAuthorizations;
    }
    public void setMemberAuthorizations(List<MemberAuthorizationDTO> memberAuthorizations) {
        this.memberAuthorizations = memberAuthorizations;
    }
}
