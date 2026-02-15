package pt.tecnico.ChainOfProduct.document.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import pt.tecnico.ChainOfProduct.document.domain.Document;

import java.util.List;
import java.util.Optional;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {
    
    // Find all documents by txId
    Optional<Document> findByTxId(String txId);

    // Find all documents by seller
    List<Document> findBySeller(String seller);
    
    // Find all documents by buyer
    List<Document> findByBuyer(String buyer);
    
    // Find documents where a party is either seller or buyer
    List<Document> findBySellerOrBuyer(String seller, String buyer);
    
    // Find documents by seller and buyer
    List<Document> findBySellerAndBuyer(String seller, String buyer);
}
