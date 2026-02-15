package pt.tecnico.ChainOfProduct.document;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pt.tecnico.ChainOfProduct.document.domain.Document;
import pt.tecnico.ChainOfProduct.document.repository.DocumentRepository;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class DocumentService {
    
    @Autowired
    private DocumentRepository documentRepository;
    
    // Create a new document
    public Document createDocument(Document document) {
        return documentRepository.save(document);
    }
    
    // Create a new document with parameters
    public Document createDocument(String txId, String seller, String buyer, String iv, String encryptedData, String nonce, String signature) {
        Document document = new Document(txId, seller, buyer, iv, encryptedData, nonce, signature);
        return documentRepository.save(document);
    }
    
    // Get all documents
    public List<Document> getAllDocuments() {
        return documentRepository.findAll();
    }
    
    // Get document by ID
    public Optional<Document> getDocumentByTxId(String id) {
        return documentRepository.findByTxId(id);
    }
    
    // Get documents by seller
    public List<Document> getDocumentsBySeller(String seller) {
        return documentRepository.findBySeller(seller);
    }
    
    // Get documents by buyer
    public List<Document> getDocumentsByBuyer(String buyer) {
        return documentRepository.findByBuyer(buyer);
    }
    
    // Get documents where a party is either seller or buyer
    public List<Document> getDocumentsByParty(String party) {
        return documentRepository.findBySellerOrBuyer(party, party);
    }
    
    // Get documents by seller and buyer
    public List<Document> getDocumentsBySellerAndBuyer(String seller, String buyer) {
        return documentRepository.findBySellerAndBuyer(seller, buyer);
    }
    
    // Update an existing document
    public Document updateDocument(Long id, Document updatedDocument) {
        return documentRepository.findById(id)
            .map(document -> {
                document.setSeller(updatedDocument.getSeller());
                document.setBuyer(updatedDocument.getBuyer());
                document.setIv(updatedDocument.getIv());
                document.setEncryptedData(updatedDocument.getEncryptedData());
                document.setNonce(updatedDocument.getNonce());
                document.setSignature(updatedDocument.getSignature());
                return documentRepository.save(document);
            })
            .orElseThrow(() -> new RuntimeException("Document not found with id: " + id));
    }
    
    // Update encrypted data and related fields
    public Document updateEncryptedData(Long id, String iv, String encryptedData, String nonce) {
        return documentRepository.findById(id)
            .map(document -> {
                document.setIv(iv);
                document.setEncryptedData(encryptedData);
                document.setNonce(nonce);
                return documentRepository.save(document);
            })
            .orElseThrow(() -> new RuntimeException("Document not found with id: " + id));
    }
    
    // Update signature
    public Document updateSignature(Long id, String signature) {
        return documentRepository.findById(id)
            .map(document -> {
                document.setSignature(signature);
                return documentRepository.save(document);
            })
            .orElseThrow(() -> new RuntimeException("Document not found with id: " + id));
    }
    
    // Delete a document by ID
    public void deleteDocument(Long id) {
        if (!documentRepository.existsById(id)) {
            throw new RuntimeException("Document not found with id: " + id);
        }
        documentRepository.deleteById(id);
    }
    
    // Delete all documents by seller
    public void deleteDocumentsBySeller(String seller) {
        List<Document> documents = documentRepository.findBySeller(seller);
        documentRepository.deleteAll(documents);
    }
    
    // Delete all documents by buyer
    public void deleteDocumentsByBuyer(String buyer) {
        List<Document> documents = documentRepository.findByBuyer(buyer);
        documentRepository.deleteAll(documents);
    }
    
    // Check if document exists between seller and buyer
    public boolean documentExists(String seller, String buyer) {
        return !documentRepository.findBySellerAndBuyer(seller, buyer).isEmpty();
    }
    
    // Count documents by seller
    public int countDocumentsBySeller(String seller) {
        return documentRepository.findBySeller(seller).size();
    }
    
    // Count documents by buyer
    public int countDocumentsByBuyer(String buyer) {
        return documentRepository.findByBuyer(buyer).size();
    }
}
