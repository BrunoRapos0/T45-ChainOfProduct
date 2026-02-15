package pt.tecnico.ChainOfProduct.groupserver.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pt.tecnico.ChainOfProduct.groupserver.domain.Group;
import pt.tecnico.ChainOfProduct.groupserver.dto.AddMemberRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.CreateGroupRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.GrantAccessRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.GroupMembershipDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.GroupResponseDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.MessageResponseDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.RemoveMemberRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.service.GroupService;

import java.util.logging.Logger;

/**
 * REST Controller for Group Management.
 * 
 * SECURITY MODEL:
 * - Only accessible via mutual TLS from Transaction Server
 * - Transaction Server is responsible for all authorization checks
 * - This service is a pure policy oracle for group membership and access
 * 
 * ENDPOINTS:
 * - POST /groups - Create a group
 * - DELETE /groups/{groupName} - Delete a group
 * - POST /groups/{groupName}/members - Add a member
 * - DELETE /groups/{groupName}/members - Remove a member
 * - POST /groups/{groupName}/accesses - Grant transaction access
 * - DELETE /groups/{groupName}/accesses/{transactionID} - Revoke transaction access
 */
@RestController
@RequestMapping("/groups")
public class GroupController {
    
    private static final Logger logger = Logger.getLogger(GroupController.class.getName());
    
    @Autowired
    private GroupService groupService;


    
    /**
     * Create a new group.
     * 
     * POST /groups
     * {
     *   "name": "European Suppliers",
     *   "owner": "CN=AdminUser",
     *   "initialMembers": ["CN=CompanyA", "CN=CompanyB"]
     * }
     */
    @PostMapping
    public ResponseEntity<?> createGroup(@RequestBody CreateGroupRequestDTO request) {
        try {
            Group group = groupService.createGroup(
                request.getGroupName(),
                request.getOwner(),
                request.getMembers()
            );
            
            logger.info("Created group: " + group.getName() + " owned by " + group.getOwner() + " with " + 
                       group.getMembers().size() + " members");
            
            GroupResponseDTO response = groupService.toGroupResponseDTO(group);
            return new ResponseEntity<>(response, HttpStatus.CREATED);
        } catch (IllegalArgumentException e) {
            logger.warning("Failed to create group: " + e.getMessage());
            return new ResponseEntity<>(new MessageResponseDTO(e.getMessage()), HttpStatus.CONFLICT);
        }
    }
    
    /**
     * Delete a group.
     * 
     * DELETE /groups/{groupName}
     */
    @DeleteMapping("/{groupName}")
    public ResponseEntity<?> deleteGroup(@PathVariable String groupName) {
        try {
            groupService.deleteGroup(groupName);
            logger.info("Deleted group: " + groupName);
            return ResponseEntity.ok(new MessageResponseDTO("Group deleted successfully"));
        } catch (IllegalArgumentException e) {
            logger.warning("Failed to delete group: " + e.getMessage());
            return new ResponseEntity<>(new MessageResponseDTO(e.getMessage()), HttpStatus.NOT_FOUND);
        }
    }
    
    /**
     * Get a group by name.
     * 
     * GET /groups/{groupName}
     */
    @GetMapping("/{groupName}")
    public ResponseEntity<?> getGroup(@PathVariable String groupName) {
        try {
            Group group = groupService.getGroup(groupName)
                .orElseThrow(() -> new IllegalArgumentException("Group not found: " + groupName));
            
            logger.info("Retrieved group: " + groupName);
            logger.info("Group details - Owner: " + group.getOwner() + ", Members: " + group.getMembers().size());
            
            GroupResponseDTO response = groupService.toGroupResponseDTO(group);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            logger.warning("Failed to retrieve group: " + e.getMessage());
            return new ResponseEntity<>(new MessageResponseDTO(e.getMessage()), HttpStatus.NOT_FOUND);
        }
    }
    
    /**
     * Get current membership of a group.
     * 
     * This is called by Transaction Server to fetch members for disclosure.
     * 
     * GET /groups/{groupName}/membership
     */
    @GetMapping("/{groupName}/membership")
    public ResponseEntity<?> getMembership(@PathVariable String groupName) {
        try {
            GroupMembershipDTO membership = groupService.getCurrentMembership(groupName);
            
            logger.info("Returning membership for group " + groupName + ": " + 
                       membership.getMembers().size() + " members");
            
            return ResponseEntity.ok(membership);
        } catch (IllegalArgumentException e) {
            logger.warning("Group not found: " + groupName);
            return new ResponseEntity<>(new MessageResponseDTO(e.getMessage()), HttpStatus.NOT_FOUND);
        }
    }
    
    /**
     * Add a member to a group.
     * 
     * POST /groups/{groupName}/members
     * {
     *   "memberCN": "CN=NewCompany"
     * }
     */
    @PostMapping("/{groupName}/members")
    public ResponseEntity<?> addMember(
            @PathVariable String groupName,
            @RequestBody AddMemberRequestDTO request) {
        try {
            Group group = groupService.addMember(groupName, request.getMember());
            
            logger.info("Added member " + request.getMember() + " to group " + groupName);
            
            GroupResponseDTO response = groupService.toGroupResponseDTO(group);
            return new ResponseEntity<>(response, HttpStatus.CREATED);
        } catch (IllegalArgumentException e) {
            logger.warning("Failed to add member: " + e.getMessage());
            return new ResponseEntity<>(new MessageResponseDTO(e.getMessage()), HttpStatus.NOT_FOUND);
        }
    }
    
    /**
     * Remove a member from a group.
     * 
     * DELETE /groups/{groupName}/members
     * {
     *   "memberCN": "CN=CompanyA"
     * }
     */
    @DeleteMapping("/{groupName}/members/{memberName}")
    public ResponseEntity<?> removeMember(
            @PathVariable String groupName,
            @PathVariable String memberName) {
        try {
            Group group = groupService.removeMember(groupName, memberName);
            
            logger.warning("REVOCATION: Removed " + memberName + " from " + groupName + 
                          ". This does NOT revoke past access grants!");
            
            GroupResponseDTO response = groupService.toGroupResponseDTO(group);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            logger.warning("Failed to remove member: " + e.getMessage());
            return new ResponseEntity<>(new MessageResponseDTO(e.getMessage()), HttpStatus.NOT_FOUND);
        }
    }
    
    /**
     * Grant access to a transaction for a group.
     * 
     * POST /groups/{groupName}/accesses
     * {
     *   "transactionId": 12345
     * }
     */
    @PostMapping("/{groupName}/accesses")
    public ResponseEntity<?> grantTransactionAccess(
            @PathVariable String groupName,
            @RequestBody GrantAccessRequestDTO request) {
        try {
            groupService.grantTransactionAccess(groupName, request.getTxId());
            
            logger.info("Granted access to transaction " + request.getTxId() + 
                       " for group " + groupName);
            
            return new ResponseEntity<>(new MessageResponseDTO("Transaction access granted"), HttpStatus.CREATED);
        } catch (IllegalArgumentException e) {
            logger.warning("Failed to grant transaction access: " + e.getMessage());
            return new ResponseEntity<>(new MessageResponseDTO(e.getMessage()), HttpStatus.NOT_FOUND);
        }
    }
    
    /**
     * Revoke access to a transaction for a group.
     * 
     * DELETE /groups/{groupName}/accesses/{transactionId}
     */
    @DeleteMapping("/{groupName}/accesses/{transactionId}")
    public ResponseEntity<?> revokeTransactionAccess(
            @PathVariable String groupName,
            @PathVariable String transactionId) {
        try {
            groupService.revokeTransactionAccess(groupName, transactionId);
            
            logger.warning("REVOCATION: Revoked access to transaction " + transactionId + 
                          " for group " + groupName + ". This does NOT revoke individual member access!");
            
            return ResponseEntity.ok(new MessageResponseDTO("Transaction access revoked"));
        } catch (IllegalArgumentException e) {
            logger.warning("Failed to revoke transaction access: " + e.getMessage());
            return new ResponseEntity<>(new MessageResponseDTO(e.getMessage()), HttpStatus.NOT_FOUND);
        }
    }
    
    /**
     * Check if a client has access to a transaction through at least one group.
     * 
     * GET /groups/verify-access?memberCN={memberCN}&transactionId={transactionId}
     * 
     * @return true if the member has access to the transaction through at least one group, false otherwise
     */
    @GetMapping("/verify-access")
    public ResponseEntity<Boolean> verifyGroupTransactionAccess(
            @RequestParam String memberCN,
            @RequestParam String transactionId) {
        try {
            boolean hasAccess = groupService.hasAccessThroughAnyGroup(memberCN, transactionId);
            
            logger.info("Access check for " + memberCN + " on transaction " + transactionId + ": " + hasAccess);
            
            return ResponseEntity.ok(hasAccess);
        } catch (Exception e) {
            logger.warning("Error checking group transaction access: " + e.getMessage());
            return ResponseEntity.ok(false);
        }
    }
}
