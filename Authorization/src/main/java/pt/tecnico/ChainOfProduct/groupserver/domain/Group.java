package pt.tecnico.ChainOfProduct.groupserver.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "groups", uniqueConstraints = @UniqueConstraint(columnNames = "name"))
public class Group {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Getter
    private Long id;
    
    @Column(nullable = false)
    @Getter @Setter
    private String name;
    
    /**
     * Certificate Common Name (CN) of the group owner.
     * The owner has administrative rights over the group.
     */
    @Column(nullable = false)
    @Getter @Setter
    private String owner;
    
    /**
     * Current members of this group.
     * 
     * IMPORTANT: This is the CURRENT membership only.
     * Historical changes are NOT tracked at the group level.
     * Disclosure audit relies on Access records in Transaction Server.
     */
    @OneToMany(mappedBy = "group", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Getter
    private List<GroupMember> members = new ArrayList<>();
    
    /**
     * List of transaction IDs that this group can access.
     * 
     * These are document/transaction IDs from the Transaction Server
     * that have been disclosed to this group.
     */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "group_accessible_transactions", joinColumns = @JoinColumn(name = "group_id"))
    @Column(name = "transaction_id")
    @Getter
    private List<String> accessibleTransactions = new ArrayList<>();
    
    public Group() {
    }
    
    public Group(String name, String owner) {
        this();
        this.name = name;
        this.owner = owner;
    }
    
    /**
     * Add a member to this group.
     * 
     * @param memberCN Certificate Common Name of the member
     */
    public void addMember(String memberCN) {
        if (hasMember(memberCN)) {
            return; // Already a member
        }
        GroupMember member = new GroupMember(this, memberCN);
        members.add(member);
    }
    
    public void removeMember(String memberCN) {
        members.removeIf(m -> m.getMemberCN().equals(memberCN));
    }
    
    /**
     * Check if CN is a member of this group.
     */
    public boolean hasMember(String memberCN) {
        return members.stream().anyMatch(m -> m.getMemberCN().equals(memberCN));
    }
    
    /**
     * Get list of member CNs for disclosure.
     */
    public List<String> getMemberCNs() {
        return members.stream()
            .map(GroupMember::getMemberCN)
            .toList();
    }
    
    /**
     * Grant access to a transaction for this group.
     * 
     * @param transactionId The transaction ID to grant access to
     */
    public void grantAccessToTransaction(String transactionId) {
        if (!accessibleTransactions.contains(transactionId)) {
            accessibleTransactions.add(transactionId);
        }
    }
    
    /**
     * Revoke access to a transaction for this group.
     * 
     * @param transactionId The transaction ID to revoke access from
     */
    public void revokeAccessToTransaction(String transactionId) {
        accessibleTransactions.remove(transactionId);
    }
    
    /**
     * Check if this group has access to a specific transaction.
     * 
     * @param transactionId The transaction ID to check
     * @return true if the group can access this transaction
     */
    public boolean canAccessTransaction(String transactionId) {
        return accessibleTransactions.contains(transactionId);
    }
    
    @Override
    public String toString() {
        return "Group{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", memberCount=" + members.size() +
                '}';
    }
}
