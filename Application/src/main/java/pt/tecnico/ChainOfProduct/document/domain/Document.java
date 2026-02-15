package pt.tecnico.ChainOfProduct.document.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "document",
         uniqueConstraints = @UniqueConstraint(columnNames = {"tx_id"}))
public class Document {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Getter private Long id;
    
    @Column(name = "tx_id", nullable = false, unique = true)
    @Setter @Getter private String txId;

    @Column(name = "seller", nullable = false)
    @Setter @Getter private String seller;
    
    @Column(name = "buyer", nullable = false)
    @Setter @Getter private String buyer;
    
    @Column(name = "iv", nullable = false, length = 500)
    @Setter @Getter private String iv;
    
    @Column(name = "encrypted_data", nullable = false, columnDefinition = "TEXT")
    @Setter @Getter private String encryptedData;
    
    @Column(name = "nonce", nullable = false, length = 500)
    @Setter @Getter private String nonce;
    
    @Column(name = "signature", nullable = false, length = 1000)
    @Setter @Getter private String signature;
    
    // Default constructor
    public Document() {
    }
    
    // Constructor with all fields except id
    public Document(String txId, String buyer, String seller, String iv, String encryptedData, String nonce, String signature) {
        this.txId = txId;
        this.buyer = buyer;
        this.seller = seller;
        this.iv = iv;
        this.encryptedData = encryptedData;
        this.nonce = nonce;
        this.signature = signature;
    }
    
    @Override
    public String toString() {
        return "Document{" +
                "txId=" + txId +
                ", buyer='" + buyer + '\'' +
                ", seller='" + seller + '\'' +
                ", iv='" + iv + '\'' +
                ", encryptedData='" + encryptedData + '\'' +
                ", nonce='" + nonce + '\'' +
                ", signature='" + signature + '\'' +
                '}';
    }
}
