package pt.tecnico.ChainOfProduct.access.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import pt.tecnico.ChainOfProduct.access.domain.Access;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccessRepository extends JpaRepository<Access, Long> {
    
    // Find all access records by transaction ID
    List<Access> findByTxId(String txId);
    
    // Find all access records shared with a specific party
    List<Access> findBySharedWith(String sharedWith);
    
    // Find all access records wrapped by a specific party
    List<Access> findByWrappingBy(String wrappingBy);
    
    // Find access records by transaction ID and shared with
    Optional<Access> findByTxIdAndSharedWith(String txId, String sharedWith);
}
