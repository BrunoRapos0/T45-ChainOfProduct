package pt.tecnico.ChainOfProduct.access.dto;

import java.util.List;


public class AccessGroupRequestDTO {
    List<String> accesses;
    List<MemberDTO> members;


    public AccessGroupRequestDTO(
        List<String> accesses,
        List<MemberDTO> members
    ) {
        this.accesses = accesses;
        this.members = members;
    }
 
  
    public List<String> getAccesses() {
        return accesses;
    }
    public void setAccesses(List<String> accesses) {
        this.accesses = accesses;
    }
    public List<MemberDTO> getMembers() {
        return members;
    }
    public void setMembers(List<MemberDTO> members) {
        this.members = members;
    }
}
