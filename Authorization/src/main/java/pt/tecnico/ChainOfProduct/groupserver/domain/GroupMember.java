package pt.tecnico.ChainOfProduct.groupserver.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * GroupMember represents membership of a participant in a group.
 * 
 * Identity is based on X.509 certificate Common Name (CN).
 * 
 * SECURITY NOTE: This is NOT a cryptographic proof of membership.
 * It is simply a database record that the Transaction Server trusts.
 * 
 * The Transaction Server must verify that the requester (seller/buyer)
 * is authorized to trigger disclosure to this group.
 */
@Entity
@Table(name = "group_members", 
       uniqueConstraints = @UniqueConstraint(columnNames = {"group_id", "member_cn"}))
public class GroupMember {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Getter
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    @Getter @Setter
    private Group group;
    
    /**
     * Certificate Common Name (CN) of the member.
     * Must match the CN in their X.509 client certificate.
     */
    @Column(name = "member_cn", nullable = false, length = 255)
    @Getter @Setter
    private String memberCN;
    
    @Column(name = "added_at", nullable = false, updatable = false)
    @Getter
    private LocalDateTime addedAt;
    
    public GroupMember() {
        this.addedAt = LocalDateTime.now();
    }
    
    public GroupMember(Group group, String memberCN) {
        this();
        this.group = group;
        this.memberCN = memberCN;
    }
    
    @Override
    public String toString() {
        return "GroupMember{" +
                "id=" + id +
                ", memberCN='" + memberCN + '\'' +
                ", addedAt=" + addedAt +
                '}';
    }
}
