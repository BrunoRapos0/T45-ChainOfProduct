package pt.tecnico.ChainOfProduct.access.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "access", 
       uniqueConstraints = @UniqueConstraint(columnNames = {"tx_id", "shared_with"}))
public class Access {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Getter private Long id;
    
    @Column(name = "tx_id", nullable = false)
    @Setter @Getter private String txId;
    
    @Column(name = "shared_with", nullable = false)
    @Setter @Getter private String sharedWith;

    
    @Column(name = "wrapping_by", nullable = true)
    @Setter @Getter private String wrappingBy;

    // The wrapped symmetric key (Base64-encoded)
    // Wrapped with the public key specified in 'sharedWith'
    @Column(name = "wrapped_key", nullable = false, columnDefinition = "TEXT")
    @Setter @Getter private String wrappedKey;
    
    // Default constructor
    public Access() {
    }

    // When creating a new Access
    // Only allow the wrappingBy if it is either the seller or the buyer of the document
    // TODO
    
    // Constructor with all fields except id
    public Access(String txId, String sharedWith, String wrappingBy, String wrappedKey) {
        this.txId = txId;
        this.sharedWith = sharedWith;
        this.wrappingBy = wrappingBy;
        this.wrappedKey = wrappedKey;
    }
    
    @Override
    public String toString() {
        return "Access{" +
                "id=" + id +
                ", txId=" + txId +
                ", sharedWith='" + sharedWith + '\'' +
                ", wrappingBy='" + wrappingBy + '\'' +
                ", wrappedKey='" + wrappedKey + '\'' +
                '}';
    }
}
