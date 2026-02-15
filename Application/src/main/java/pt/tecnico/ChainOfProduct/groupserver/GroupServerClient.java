package pt.tecnico.ChainOfProduct.groupserver;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import pt.tecnico.ChainOfProduct.access.dto.AccessCreateGroupRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.AddMemberToGroupRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.CreateGroupRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.GrantTransactionAccessToGroupRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.GroupDetailsResponseDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.GroupMembershipDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.RevokeTransactionAccessFromGroupRequestDTO;

import java.util.logging.Logger;

/**
 * Client for communicating with the internal Group Server.
 * 
 * ARCHITECTURE NOTE:
 * This is the ONLY component in Transaction Server that talks to Group Server.
 * Clients never access Group Server directly.
 * 
 * SECURITY:
 * - Communicates over HTTPS with mutual TLS (mTLS)
 * - Uses client certificate (transaction-server-keystore.p12) to authenticate
 * - Verifies Group Server certificate against CA
 * - Transaction Server is responsible for authorization before calling this
 */
@Component
public class GroupServerClient {

    private static final Logger logger = Logger.getLogger(GroupServerClient.class.getName());

    @Value("${groupserver.url}")
    private String groupServerUrl;

    private final RestTemplate restTemplate;

    /**
     * Constructor with SSL-configured RestTemplate.
     * 
     * @param restTemplate RestTemplate configured for mTLS with Group Server
     *                     (see GroupServerSSLConfig)
     */
    @Autowired
    public GroupServerClient(@Qualifier("groupServerRestTemplate") RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
        logger.info("GroupServerClient initialized with SSL-enabled RestTemplate");
    }

    /**
     * Get the details of a group by its name.
     * 
     * @param groupName Group name to retrieve details for
     * @return Group details response
     * @throws RuntimeException if group does not exist or retrieval fails
     */
    public ResponseEntity<GroupDetailsResponseDTO> getGroupDetails(String groupName) throws RuntimeException {
        String url = groupServerUrl + "/groups/" + groupName;

        try {
            ResponseEntity<GroupDetailsResponseDTO> response = restTemplate.getForEntity(url,
                    GroupDetailsResponseDTO.class);
            logger.info("Successfully retrieved details for group: " + groupName);
            return response;
        } catch (Exception e) {
            logger.severe("Failed to retrieve group details: " + e.getMessage());
            throw new RuntimeException("Failed to retrieve details for group " + groupName, e);
        }
    }

    /**
     * Create a new group with members.
     * 
     * @param request Group creation request with groupId, name, description, and
     *                initial members
     * @throws RuntimeException if group already exists or creation fails
     */
    public ResponseEntity<Void> createGroup(CreateGroupRequestDTO request) throws RuntimeException {
        String url = groupServerUrl + "/groups";

        try {
            ResponseEntity<Void> response = restTemplate.postForEntity(url, request, Void.class);
            logger.info("Successfully created group: " + request.getGroupName());
            return response;
        } catch (Exception e) {
            logger.severe("Failed to create group: " + e.getMessage());
            throw new RuntimeException("Failed to create group " + request.getGroupName(), e);
        }
    }

    /**
     * Delete an existing group
     * 
     * @param groupId
     * @throws RuntimeException if group does not exist or deletion fails
     */
    public ResponseEntity<Void> deleteGroup(String groupId) throws RuntimeException {
        String url = groupServerUrl + "/groups/" + groupId;

        try {
            ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.DELETE, null, Void.class);
            logger.info("Successfully deleted group: " + groupId);
            return response;
        } catch (Exception e) {
            logger.severe("Failed to delete group: " + e.getMessage());
            throw new RuntimeException("Failed to delete group " + groupId, e);
        }
    }

    /**
     * Add a member to an existing group
     * 
     * @param request Add member request with groupName and member CNs
     * @throws RuntimeException if group does not exist or addition fails
     */
    public ResponseEntity<Void> addMember(AddMemberToGroupRequestDTO request) throws RuntimeException {
        String url = groupServerUrl + "/groups/" + request.getGroupName() + "/members";

        try {
            ResponseEntity<Void> response = restTemplate.postForEntity(url, request, Void.class);
            logger.info("Successfully added member " + request.getMember() + " to group: " + request.getGroupName());
            return response;
        } catch (Exception e) {
            logger.severe("Failed to add member to group: " + e.getMessage());
            throw new RuntimeException("Failed to add member to group " + request.getGroupName(), e);
        }
    }

    /**
     * Remove a member from an existing group
     * 
     * @param request Remove member request with groupName and member CNs
     * @throws RuntimeException if group does not exist or removal fails
     */
    public ResponseEntity<Void> removeMember(String groupName, String memberName) throws RuntimeException {
        String url = groupServerUrl + "/groups/" + groupName + "/members/" + memberName;

        try {
            ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.DELETE, null,
                    Void.class);
            logger.info(
                    "Successfully removed member " + memberName + " from group: " + groupName);
            return response;
        } catch (Exception e) {
            logger.severe("Failed to remove member from group: " + e.getMessage());
            throw new RuntimeException("Failed to remove member from group " + groupName, e);
        }
    }

    /**
     * Add a new access to a transaction for a group.
     * 
     * @param groupName The name of the group
     * @param request Grant transaction access request with txId
     * @throws RuntimeException if operation fails
     */
    public ResponseEntity<Void> grantTransactionAccess(String groupName, GrantTransactionAccessToGroupRequestDTO request)
            throws RuntimeException {
        String url = groupServerUrl + "/groups/" + groupName + "/accesses";

        try {
            ResponseEntity<Void> response = restTemplate.postForEntity(url, request, Void.class);
            logger.info("Successfully added transaction access " + request.getTxId() + " to group: "
                    + groupName);
            return response;
        } catch (Exception e) {
            logger.severe("Failed to add transaction access to group: " + e.getMessage());
            throw new RuntimeException("Failed to add transaction access to group " + groupName, e);
        }
    }

    /**
     * Revoke access to a transaction from a group.
     * 
     * @param request Revoke transaction access request with groupName and txId
     * @throws RuntimeException if operation fails
     */
    public ResponseEntity<Void> revokeTransactionAccess(RevokeTransactionAccessFromGroupRequestDTO request)
            throws RuntimeException {
        String url = groupServerUrl + "/groups/" + request.getGroupName() + "/accesses/" + request.getTxId();

        try {
            ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.DELETE, null, Void.class);
            logger.info("Successfully revoked transaction access " + request.getTxId() + " from group: " + request.getGroupName());
            return response;
        } catch (Exception e) {
            logger.severe("Failed to revoke transaction access from group: " + e.getMessage());
            throw new RuntimeException("Failed to revoke transaction access from group " + request.getGroupName(), e);
        }
    }

    /**
     * Verify if a client identity is a member of a specific group.
     * 
     * This is called during document access to verify that the requesting
     * client has group membership before granting access.
     * 
     * @param groupId Business identifier of the group
     * @param clientIdentity The CN of the client to verify
     * @return true if the client is a member of the group, false otherwise
     */
    public boolean isMemberOfGroup(String groupId, String clientIdentity) {
        logger.info("Verifying if " + clientIdentity + " is member of group: " + groupId);
        
        try {
            GroupMembershipDTO membership = getMembership(groupId);
            boolean isMember = membership.getMembers().contains(clientIdentity);
            
            logger.info("Client " + clientIdentity + " membership in " + groupId + ": " + isMember);
            
            return isMember;
        } catch (Exception e) {
            logger.warning("Failed to verify group membership: " + e.getMessage());
            return false;
        }
    }

    /**
     * Fetch current membership of a group.
     * 
     * This is called during group-based disclosure to get the list of
     * CNs that should receive individually wrapped keys.
     * 
     * @param groupId Business identifier of the group
     * @return Current membership list
     * @throws RuntimeException if group not found or network error
     */
    public GroupMembershipDTO getMembership(String groupId) {
        String url = groupServerUrl + "/groups/" + groupId + "/membership";
        
        logger.info("Fetching membership for group: " + groupId);
        
        try {
            GroupMembershipDTO membership = restTemplate.getForObject(url, GroupMembershipDTO.class);
            
            if (membership == null) {
                throw new RuntimeException("Group not found: " + groupId);
            }
            
            logger.info("Group " + groupId + " has " + membership.getMembers().size() + " members");
            
            return membership;
        } catch (Exception e) {
            logger.severe("Failed to fetch group membership: " + e.getMessage());
            throw new RuntimeException("Group Server communication failed for group " + groupId, e);
        }
    }

    /**
     * Verify if a client has access to a transaction through at least one group.
     * 
     * This checks all groups to see if the member belongs to at least one group
     * that has been granted access to the specified transaction.
     * 
     * @param memberCN The CN of the client to verify
     * @param transactionId The transaction ID to check access for
     * @return true if the client has access through any group, false otherwise
     */
    public boolean hasGroupAccessToTransaction(String memberCN, String transactionId) {
        String url = groupServerUrl + "/groups/verify-access?memberCN=" + memberCN + "&transactionId=" + transactionId;
        
        logger.info("Verifying if " + memberCN + " has group access to transaction: " + transactionId);
        
        try {
            Boolean hasAccess = restTemplate.getForObject(url, Boolean.class);
            
            if (hasAccess == null) {
                logger.warning("Received null response from group access verification");
                return false;
            }
            
            logger.info("Client " + memberCN + " group access to transaction " + transactionId + ": " + hasAccess);
            
            return hasAccess;
        } catch (Exception e) {
            logger.warning("Failed to verify group transaction access: " + e.getMessage());
            return false;
        }
    }

    
}