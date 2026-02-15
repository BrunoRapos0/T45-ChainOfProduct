package pt.tecnico.ChainOfProduct.access;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pt.tecnico.ChainOfProduct.access.domain.Access;
import pt.tecnico.ChainOfProduct.access.repository.AccessRepository;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class AccessService {
    
    @Autowired
    private AccessRepository accessRepository;
    
    // Create a new access record
    public Access createAccess(Access access) {
        return accessRepository.save(access);
    }
    
    // Create a new access record with parameters
    public Access createAccess(String txId, String sharedWith, String wrappingBy, String wrappedKey) {
        Access access = new Access(txId, sharedWith, wrappingBy, wrappedKey);
        return accessRepository.save(access);
    }
    
    // Get all access records
    public List<Access> getAllAccess() {
        return accessRepository.findAll();
    }
    
    // Get access record by ID
    public Optional<Access> getAccessById(Long id) {
        return accessRepository.findById(id);
    }
    
    // Get access records by transaction ID
    public List<Access> getAccessByTxId(String txId) {
        return accessRepository.findByTxId(txId);
    }
    
    // Get access records shared with a specific party
    public List<Access> getAccessSharedWith(String sharedWith) {
        return accessRepository.findBySharedWith(sharedWith);
    }
    
    // Get access records wrapped by a specific party
    public List<Access> getAccessWrappedBy(String wrappingBy) {
        return accessRepository.findByWrappingBy(wrappingBy);
    }
    
    // Get access record by transaction ID and shared with
    public Optional<Access> getAccessByTxIdAndSharedWith(String txId, String sharedWith) {
        return accessRepository.findByTxIdAndSharedWith(txId, sharedWith);
    }
    
    // Update an existing access record
    public Access updateAccess(Long id, Access updatedAccess) {
        return accessRepository.findById(id)
            .map(access -> {
                access.setTxId(updatedAccess.getTxId());
                access.setSharedWith(updatedAccess.getSharedWith());
                access.setWrappingBy(updatedAccess.getWrappingBy());
                access.setWrappedKey(updatedAccess.getWrappedKey());
                return accessRepository.save(access);
            })
            .orElseThrow(() -> new RuntimeException("Access record not found with id: " + id));
    }
    
    // Update wrapped key for an access record
    public Access updateWrappedKey(Long id, String wrappedKey) {
        return accessRepository.findById(id)
            .map(access -> {
                access.setWrappedKey(wrappedKey);
                return accessRepository.save(access);
            })
            .orElseThrow(() -> new RuntimeException("Access record not found with id: " + id));
    }
    
    // Delete an access record by ID
    public void deleteAccess(Long id) {
        if (!accessRepository.existsById(id)) {
            throw new RuntimeException("Access record not found with id: " + id);
        }
        accessRepository.deleteById(id);
    }
    
    // Delete all access records for a transaction
    public void deleteAccessByTxId(String txId) {
        List<Access> accessList = accessRepository.findByTxId(txId);
        accessRepository.deleteAll(accessList);
    }
    
    // Check if access exists for a transaction and party
    public boolean accessExists(String txId, String sharedWith) {
        return !accessRepository.findByTxIdAndSharedWith(txId, sharedWith).isEmpty();
    }
    
    // Count access records for a transaction
    public long countAccessByTxId(String txId) {
        return accessRepository.findByTxId(txId).size();
    }
}
