package pt.tecnico.ChainOfProduct.groupserver.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pt.tecnico.ChainOfProduct.groupserver.domain.GroupMember;

import java.util.List;
import java.util.Optional;

@Repository
public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {
    
    /**
     * Find all members of a specific group by group name.
     */
    List<GroupMember> findByGroup_Name(String name);
    
    /**
     * Find a specific membership record by group name and member CN.
     */
    Optional<GroupMember> findByGroup_NameAndMemberCN(String name, String memberCN);
}
