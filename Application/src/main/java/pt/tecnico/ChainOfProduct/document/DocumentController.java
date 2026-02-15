package pt.tecnico.ChainOfProduct.document;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import pt.tecnico.ChainOfProduct.document.domain.Document;
import pt.tecnico.ChainOfProduct.document.dto.DocumentRequestDTO;
import pt.tecnico.ChainOfProduct.document.dto.DocumentResponseDTO;
import pt.tecnico.ChainOfProduct.access.AccessService;
import pt.tecnico.ChainOfProduct.access.domain.Access;

import java.util.List;
import java.util.Optional;

import pt.tecnico.ChainOfProduct.groupserver.GroupServerClient;

import java.util.logging.Logger;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private static final Logger logger = Logger.getLogger(DocumentController.class.getName());
    
    @Autowired
    private DocumentService documentService;
    
    @Autowired
    private AccessService accessService;
    
    @Autowired
    private GroupServerClient groupServerClient;
    
    // Create a new document
    @PostMapping
    public ResponseEntity<DocumentResponseDTO> createDocument(
            @RequestBody DocumentRequestDTO requestDTO,
            HttpServletRequest request) {
        
        // Verify client identity from mTLS certificate
        String clientIdentity = (String) request.getAttribute("clientIdentity");
        
        // Verify that the client creating the document is the seller
        if (clientIdentity == null || !clientIdentity.equals(requestDTO.getSeller())) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN); // Client is not the seller
        }
        
        Document document = new Document(
            requestDTO.getTxId(),
            requestDTO.getBuyer(),
            requestDTO.getSeller(),
            requestDTO.getIv(),
            requestDTO.getEncryptedData(),
            requestDTO.getNonce(),
            requestDTO.getSignature()
        );
        
        Document savedDocument = documentService.createDocument(document);
        DocumentResponseDTO responseDTO = convertToDTO(savedDocument, null);

        
        // Create access record for the buyer
        accessService.createAccess(
            requestDTO.getTxId(),
            requestDTO.getBuyer(),
            requestDTO.getSeller(),
            requestDTO.getBuyerWrappedKey()
        );


        return new ResponseEntity<>(responseDTO, HttpStatus.CREATED);
    }
    
    // Get document by transaction ID with access verification
    // Client provides their identity, we check if they have access
    @GetMapping("/{txId}")
    public ResponseEntity<DocumentResponseDTO> getDocumentByTxId(
            @PathVariable String txId,
            HttpServletRequest request) {
        
        // Verify client identity from mTLS certificate
        String clientIdentity = (String) request.getAttribute("clientIdentity");

        Optional<Access> access = accessService.getAccessByTxIdAndSharedWith(txId, clientIdentity);

        // If its the buyer or the seller, allow access directly if document exists
        Optional<Document> document = documentService.getDocumentByTxId(txId);
        if (document.isPresent()) {
            Document doc = document.get();
            if (doc.getBuyer().equals(clientIdentity) || doc.getSeller().equals(clientIdentity)) {
                DocumentResponseDTO responseDTO = convertToDTO(doc, access.get());
                return new ResponseEntity<>(responseDTO, HttpStatus.OK);
            }
        } else {
            logger.warning("Document not found for txId=" + txId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
        
        // Check authorization server first (oracle for current authorization)
        logger.info("Checking group authorization for txId=" + txId + ", identity=" + clientIdentity);
        boolean hasGroupAccess = groupServerClient.hasGroupAccessToTransaction(clientIdentity, txId);
        
        if (!hasGroupAccess) {
            logger.warning("No group access found for txId=" + txId + ", identity=" + clientIdentity);
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }
        

        // Log the acess record retrieval
        logger.info("Access record retrieval for txId=" + txId + ", identity=" + clientIdentity + ": " + (access.isPresent() ? "FOUND" : "NOT FOUND"));

        
        if (access.isEmpty()) {
            logger.warning("Group access verified but no access record found for txId=" + txId + ", identity=" + clientIdentity);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
        
        DocumentResponseDTO responseDTO = convertToDTO(document.get(), access.get());
        return new ResponseEntity<>(responseDTO, HttpStatus.OK);
    }

    
    // Helper method to convert Document entity to DTO
    private DocumentResponseDTO convertToDTO(Document document, Access access) {
        return new DocumentResponseDTO(
            document.getTxId(),
            document.getBuyer(),
            document.getSeller(),
            document.getIv(),
            document.getEncryptedData(),
            document.getNonce(),
            document.getSignature(),
            access != null ? access.getWrappedKey() : null
        );
    }
}
