package pt.tecnico.ChainOfProduct.access;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.catalina.connector.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pt.tecnico.ChainOfProduct.access.dto.AccessRequestDTO;
import pt.tecnico.ChainOfProduct.access.dto.AccessResponseDTO;
import pt.tecnico.ChainOfProduct.access.dto.AccessResponseWithoutKeyDTO;
import pt.tecnico.ChainOfProduct.access.dto.AccessRevokeGroupTransactionAccessDTO;
import pt.tecnico.ChainOfProduct.access.domain.Access;
import pt.tecnico.ChainOfProduct.access.dto.AccessAddMemberToGroupDTO;
import pt.tecnico.ChainOfProduct.access.dto.AccessCreateGroupRequestDTO;
import pt.tecnico.ChainOfProduct.access.dto.AccessGroupRequestDTO;
import pt.tecnico.ChainOfProduct.access.dto.MemberAuthorizationDTO;
import pt.tecnico.ChainOfProduct.access.dto.MemberDTO;
import pt.tecnico.ChainOfProduct.document.domain.Document;
import pt.tecnico.ChainOfProduct.document.DocumentService;
import pt.tecnico.ChainOfProduct.groupserver.GroupServerClient;
import pt.tecnico.ChainOfProduct.groupserver.dto.AddMemberToGroupRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.CreateGroupRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.GrantTransactionAccessToGroupRequestDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.GroupDetailsResponseDTO;
import pt.tecnico.ChainOfProduct.groupserver.dto.RevokeTransactionAccessFromGroupRequestDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/access")
public class AccessController {

    private static final Logger logger = Logger.getLogger(AccessController.class.getName());

    @Autowired
    private AccessService accessService;

    @Autowired
    private DocumentService documentService;

    @Autowired
    private GroupServerClient groupServerClient;

    // Post mapping to create a new access record
    @PostMapping
    public ResponseEntity<AccessResponseDTO> createAccess(
            @RequestBody AccessRequestDTO requestDTO,
            HttpServletRequest request) {
        // Verify client identity from mTLS certificate
        String clientIdentity = (String) request.getAttribute("clientIdentity");
        // Verify that the client creating the access is the one wrapping the key
        if (clientIdentity == null || !clientIdentity.equals(requestDTO.getWrappingBy())) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN); // Client is not the one wrapping
        }
        Access access = new Access(
                requestDTO.getTxId(),
                requestDTO.getSharedWith(),
                requestDTO.getWrappingBy(),
                requestDTO.getWrappedKey()
        );
        Access savedAccess = accessService.createAccess(access);
        AccessResponseDTO responseDTO = convertToDTO(savedAccess);
        return new ResponseEntity<>(responseDTO, HttpStatus.CREATED);
    }

    // Get the clients that have acess to a certain transaction filtering by who
    // shared it
    @GetMapping("/{txId}")
    public ResponseEntity<List<AccessResponseWithoutKeyDTO>> getAccessByTxId(
            @PathVariable String txId,
            @RequestParam String sharedBy,
            HttpServletRequest request) {

        // Verify client identity from mTLS certificate
        String clientIdentity = (String) request.getAttribute("clientIdentity");

        // Get the document to verify client is seller or buyer
        Optional<Document> document = documentService.getDocumentByTxId(txId);

        if (document.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND); // Document not found
        }

        // Verify that the client is either the seller or the buyer
        if (clientIdentity == null ||
                (!clientIdentity.equals(document.get().getSeller()) &&
                        !clientIdentity.equals(document.get().getBuyer()))) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN); // Client is neither seller nor buyer
        }

        // Get all access records for this transaction
        List<Access> accessList = accessService.getAccessByTxId(txId);

        // Filter to only show access records created by the specified sharedBy
        // parameter
        List<AccessResponseWithoutKeyDTO> responseDTOs = accessList.stream()
                .filter(access -> sharedBy.equals(access.getWrappingBy()))
                .map(access -> new AccessResponseWithoutKeyDTO(
                        access.getId(),
                        access.getTxId(),
                        access.getSharedWith(),
                        access.getWrappingBy()))
                .collect(Collectors.toList());

        return new ResponseEntity<>(responseDTOs, HttpStatus.OK);
    }

    @PostMapping("/groups")
    public ResponseEntity<String> createGroup(
            @RequestBody AccessCreateGroupRequestDTO request,
            HttpServletRequest httpRequest) {
        

        String clientIdentity = (String) httpRequest.getAttribute("clientIdentity");        
        logger.info("Client " + clientIdentity + " requesting to create group: " + request.getGroupName());

        // Create group via Group Server
        try {
            CreateGroupRequestDTO groupRequest = new CreateGroupRequestDTO(
                    request.getGroupName(),
                    clientIdentity,
                    request.getMembers());
            
            logger.info("Sending create group request to Group Server for group: " + request.getGroupName());

            ResponseEntity<?> response = groupServerClient.createGroup(groupRequest);
            return new ResponseEntity<>("Group created successfully", response.getStatusCode());
        } catch (RuntimeException e) {
            logger.severe("Failed to create group: " + e.getMessage());
            return new ResponseEntity<>("Failed to create group: " + e.getMessage(),
                    HttpStatus.BAD_REQUEST);
        }
    }

    @DeleteMapping("/groups/{groupName}")
    public ResponseEntity<String> deleteGroup(@PathVariable String groupName,
            HttpServletRequest request) {
        try {
            String clientIdentity = (String) request.getAttribute("clientIdentity");
            GroupDetailsResponseDTO responseDTO = groupServerClient.getGroupDetails(groupName).getBody();
            if(!responseDTO.getOwner().equals(clientIdentity)){
                return new ResponseEntity<>("You are not the owner of the group", HttpStatus.FORBIDDEN);
            }

            ResponseEntity<?> response = groupServerClient.deleteGroup(groupName);
            return new ResponseEntity<>("Group deleted successfully", response.getStatusCode());
        } catch (RuntimeException e) {
            logger.severe("Failed to delete group: " + e.getMessage());
            return new ResponseEntity<>("Failed to delete group: " + e.getMessage(),
                    HttpStatus.BAD_REQUEST);
        }

    }

    @PostMapping("/groups/{groupName}/members")
    public ResponseEntity<String> addMember(
            @PathVariable String groupName,
            @RequestBody AccessAddMemberToGroupDTO newMember,
            HttpServletRequest request) {
        try {
            String clientIdentity = (String) request.getAttribute("clientIdentity");
            
            GroupDetailsResponseDTO responseDTO = groupServerClient.getGroupDetails(groupName).getBody();
            if(!responseDTO.getOwner().equals(clientIdentity)){
                return new ResponseEntity<>("You are not the owner of the group", HttpStatus.FORBIDDEN);
            }

            AddMemberToGroupRequestDTO requestDTO = new AddMemberToGroupRequestDTO(
                    groupName,
                    newMember.getMember().getMemberName());

            ResponseEntity<?> response = groupServerClient.addMember(requestDTO);
            
            if (response.getStatusCode() == HttpStatus.CREATED) {
                // Add access records for the new member
                newMember.getMember().getMemberAuthorizations().forEach(ma -> {
                    // check if access already exists
                    List<Access> existingAccesses = accessService.getAccessByTxId(ma.getTxId());
                    boolean accessExists = existingAccesses.stream().anyMatch(a -> 
                            a.getSharedWith().equals(ma.getSharedWith()) &&
                            a.getWrappingBy().equals(ma.getWrappingBy()));
                    if (accessExists) {
                        logger.info("Access already exists for member " + ma.getSharedWith() +
                                " on transaction " + ma.getTxId() + ", skipping creation.");
                        return;
                    }
                    Access access = new Access(
                            ma.getTxId(),
                            ma.getSharedWith(),
                            ma.getWrappingBy(),
                            ma.getWrappedKey());
                    accessService.createAccess(access);
                    logger.info("Created access record for member " + ma.getSharedWith() +
                            " on transaction " + ma.getTxId());
                });
            } else {
                return new ResponseEntity<>("Failed to add member", response.getStatusCode());
            }

            return new ResponseEntity<>("Members added successfully", response.getStatusCode());
        } catch (RuntimeException e) {
            logger.severe("Failed to add members to group: " + e.getMessage());
            return new ResponseEntity<>("Failed to add members: " + e.getMessage(),
                    HttpStatus.BAD_REQUEST);
        }
    }

    @DeleteMapping("/groups/{groupName}/members/{memberName}")
    public ResponseEntity<String> removeMember(
            @PathVariable String groupName,
            @PathVariable String memberName,
            HttpServletRequest request) {
        try {
            String clientIdentity = (String) request.getAttribute("clientIdentity");

            GroupDetailsResponseDTO responseDTO = groupServerClient.getGroupDetails(groupName).getBody();
            if(!responseDTO.getOwner().equals(clientIdentity)){
                return new ResponseEntity<>("You are not the owner of the group", HttpStatus.FORBIDDEN);
            }

            ResponseEntity<?> response = groupServerClient.removeMember(groupName, memberName);
            if(response.getStatusCode() == HttpStatus.OK){
                return new ResponseEntity<>("Member removed successfully", response.getStatusCode());
            }
            return new ResponseEntity<>("Failed to remove member", response.getStatusCode());
        } catch (RuntimeException e) {
            logger.severe("Failed to remove members from group: " + e.getMessage());
            return new ResponseEntity<>("Failed to remove members: " + e.getMessage(),
                    HttpStatus.BAD_REQUEST);
        }
    }

    @PostMapping("/groups/{groupName}/accesses")
    public ResponseEntity<?> grantTransactionAccess(
            @PathVariable String groupName,
            @RequestBody AccessGroupRequestDTO requestDTO,
            HttpServletRequest request
        ) {
        try{
              String clientIdentity = (String) request.getAttribute("clientIdentity");
              GroupDetailsResponseDTO responseDTO = groupServerClient.getGroupDetails(groupName).getBody();

                logger.info("Client " + clientIdentity + " is requesting to grant transaction access to group " + groupName);
                logger.info("Group owner is " + responseDTO.getOwner());
            if(!responseDTO.getOwner().equals(clientIdentity)){
                return new ResponseEntity<>("You are not the owner of the group", HttpStatus.FORBIDDEN);
            }

            logger.info("Granting transaction access to group " + groupName + " for transactions: " + String.join(", ", requestDTO.getAccesses()));
            // Grant access for each transaction in the list
            for (String txId : requestDTO.getAccesses()) {
                GrantTransactionAccessToGroupRequestDTO dto = new GrantTransactionAccessToGroupRequestDTO(
                        txId
                );
                ResponseEntity<?> response = groupServerClient.grantTransactionAccess(groupName, dto);
                
                if(response.getStatusCode() != HttpStatus.CREATED){
                    logger.warning("Failed to grant transaction access to group " + groupName + " for transaction " + txId);
                    return ResponseEntity.status(response.getStatusCode()).body("Failed to grant group access for transaction " + txId);
                }
                
                logger.info("Granted transaction access to group " + groupName + " for transaction " + txId);
            }
            
            // Create access records for all members
            if (requestDTO.getMembers() != null) {
                requestDTO.getMembers().forEach(member -> {
                    member.getMemberAuthorizations().forEach(ma -> {
                        // check if access already exists
                        List<Access> existingAccesses = accessService.getAccessByTxId(ma.getTxId());
                        boolean accessExists = existingAccesses.stream().anyMatch(a -> 
                                a.getSharedWith().equals(ma.getSharedWith()) &&
                                a.getWrappingBy().equals(ma.getWrappingBy()));
                        if (accessExists) {
                            logger.info("Access already exists for member " + ma.getSharedWith() +
                                    " on transaction " + ma.getTxId() + ", skipping creation.");
                            return;
                        }
                        Access access = new Access(
                                ma.getTxId(),
                                ma.getSharedWith(),
                                ma.getWrappingBy(),
                                ma.getWrappedKey());
                        accessService.createAccess(access);
                        logger.info("Created access record for member " + ma.getSharedWith() +
                                " on transaction " + ma.getTxId());
                    });
                });
            }
            
            return new ResponseEntity<>("Granted group access successfully", HttpStatus.CREATED);
        } catch (RuntimeException e) {
            logger.severe("Failed to grant group transaction access: " + e.getMessage());
            return new ResponseEntity<>("Failed to grant group access: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }   
    }

    @DeleteMapping("/groups/{groupName}/accesses/{transactionID}")
    public ResponseEntity<String> revokeGroupTransactionAccess(
            @PathVariable String groupName,
            @PathVariable String transactionID,
            HttpServletRequest request) {
        try {
            String clientIdentity = (String) request.getAttribute("clientIdentity");

            GroupDetailsResponseDTO responseDTO = groupServerClient.getGroupDetails(groupName).getBody();
            if(!responseDTO.getOwner().equals(clientIdentity)){
                return new ResponseEntity<>("You are not the owner of the group", HttpStatus.FORBIDDEN);
            }
            RevokeTransactionAccessFromGroupRequestDTO requestDTO = new RevokeTransactionAccessFromGroupRequestDTO(
                    groupName,
                    transactionID);
            ResponseEntity<?> response = groupServerClient.revokeTransactionAccess(requestDTO);
            if(response.getStatusCode() == HttpStatus.OK){
                return new ResponseEntity<>("Group transaction access revoked successfully", response.getStatusCode());
            }
            return new ResponseEntity<>("Failed to revoke group transaction access", response.getStatusCode());
        } catch (RuntimeException e) {
            logger.severe("Failed to revoke group transaction access: " + e.getMessage());
            return new ResponseEntity<>("Failed to revoke group transaction access: " + e.getMessage(),
                    HttpStatus.BAD_REQUEST);
        }
    }

    // Helper method to convert Access entity to DTO
    private AccessResponseDTO convertToDTO(Access access) {
        return new AccessResponseDTO(
                access.getId(),
                access.getTxId(),
                access.getSharedWith(),
                access.getWrappingBy(),
                access.getWrappedKey());
    }
}
