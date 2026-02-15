package pt.tecnico.ChainOfProduct.groupserver.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.tecnico.ChainOfProduct.groupserver.domain.Group;
import pt.tecnico.ChainOfProduct.groupserver.domain.GroupMember;
import pt.tecnico.ChainOfProduct.groupserver.dto.GroupMembershipDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.GroupResponseDTO;
import pt.tecnico.ChainOfProduct.groupserver.repository.GroupRepository;

import java.util.List;
import java.util.Optional;

/**
 * Service for managing groups and memberships.
 * 
 * DESIGN PHILOSOPHY:
 * - This is a simple CRUD service, NOT a cryptographic service
 * - No signatures, no proofs, no historical snapshots
 * - Returns current membership only
 * - Transaction Server is responsible for authorization and audit
 */
@Service
@Transactional
public class GroupService {
    
    @Autowired
    private GroupRepository groupRepository;
    
    /**
     * Create a new group with optional initial members.
     * @param name The name of the group
     * @param owner The certificate CN of the group owner
     * @param initialMembers Optional list of initial member CNs
     */
    public Group createGroup(String name, String owner, List<String> initialMembers) {
        if (groupRepository.existsByName(name)) {
            throw new IllegalArgumentException("Group with name " + name + " already exists");
        }
        
        Group group = new Group(name, owner);
        
        if (initialMembers != null) {
            for (String memberCN : initialMembers) {
                group.addMember(memberCN);
            }
        }
        
        return groupRepository.save(group);
    }
    
    /**
     * Get group by name.
     */
    public Optional<Group> getGroup(String name) {
        return groupRepository.findByName(name);
    }
    
    /**
     * Get all groups.
     */
    public List<Group> getAllGroups() {
        return groupRepository.findAll();
    }
    
    /**
     * Add a member to a group.
     */
    public Group addMember(String name, String memberCN) {
        Group group = groupRepository.findByName(name)
            .orElseThrow(() -> new IllegalArgumentException("Group not found: " + name));
        
        group.addMember(memberCN);
        return groupRepository.save(group);
    }
    

    public Group removeMember(String name, String memberCN) {
        Group group = groupRepository.findByName(name)
            .orElseThrow(() -> new IllegalArgumentException("Group not found: " + name));
        
        group.removeMember(memberCN);
        return groupRepository.save(group);
    }
    
    /**
     * Get current membership for disclosure purposes.
     * 
     * CRITICAL: This returns the CURRENT membership list.
     * NO historical tracking. NO cryptographic proof.
     * 
     * The Transaction Server trusts this response and must:
     * 1. Verify requester authorization
     * 2. Wrap keys for each member
     * 3. Create Access records for audit
     */
    public GroupMembershipDTO getCurrentMembership(String name) {
        Group group = groupRepository.findByName(name)
            .orElseThrow(() -> new IllegalArgumentException("Group not found: " + name));
        
        return new GroupMembershipDTO(
            group.getName(),
            group.getMemberCNs()
        );
    }
    
    /**
     * Delete a group and all its members.
     */
    public void deleteGroup(String name) {
        Group group = groupRepository.findByName(name)
            .orElseThrow(() -> new IllegalArgumentException("Group not found: " + name));
        
        groupRepository.delete(group);
    }
    
    /**
     * Grant access to a transaction for a group.
     * 
     * @param groupName The group identifier
     * @param transactionId The transaction ID to grant access to
     */
    public void grantTransactionAccess(String groupName, String transactionId) {
        Group group = groupRepository.findByName(groupName)
            .orElseThrow(() -> new IllegalArgumentException("Group not found: " + groupName));
        
        group.grantAccessToTransaction(transactionId);
        groupRepository.save(group);
    }
    
    /**
     * Revoke access to a transaction for a group.
     * 
     * @param groupName The group identifier
     * @param transactionId The transaction ID to revoke access from
     */
    public void revokeTransactionAccess(String groupName, String transactionId) {
        Group group = groupRepository.findByName(groupName)
            .orElseThrow(() -> new IllegalArgumentException("Group not found: " + groupName));
        
        group.revokeAccessToTransaction(transactionId);
        groupRepository.save(group);
    }
    
    /**
     * Check if a member has access to a transaction through group membership.
     * 
     * @param groupName The group identifier
     * @param memberCN The member's Common Name
     * @param transactionId The transaction ID
     * @return true if the member is in the group AND the group has access to the transaction
     */
    public boolean checkMemberTransactionAccess(String groupName, String memberCN, String transactionId) {
        Group group = groupRepository.findByName(groupName)
            .orElseThrow(() -> new IllegalArgumentException("Group not found: " + groupName));
        
        // Check both: is member in group AND does group have access to transaction
        boolean isMember = group.hasMember(memberCN);
        boolean groupHasAccess = group.canAccessTransaction(transactionId);
        
        return isMember && groupHasAccess;
    }
    
    /**
     * Check if a member has access to a transaction through ANY group.
     * 
     * @param memberCN The member's Common Name
     * @param transactionId The transaction ID (as String)
     * @return true if the member has access through at least one group
     */
    public boolean hasAccessThroughAnyGroup(String memberCN, String transactionId) {
        List<Group> allGroups = groupRepository.findAll();
        
        for (Group group : allGroups) {
            // Check if member is in this group AND group has access to the transaction
            if (group.hasMember(memberCN) && group.canAccessTransaction(transactionId)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * Convert Group entity to GroupResponseDTO.
     */
    public GroupResponseDTO toGroupResponseDTO(Group group) {
        return new GroupResponseDTO(
            group.getName(),
            group.getOwner(),
            group.getMemberCNs(),
            group.getAccessibleTransactions()
        );
    }
}
