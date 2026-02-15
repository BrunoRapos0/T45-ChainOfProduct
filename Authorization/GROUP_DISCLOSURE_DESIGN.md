# Group-Based Disclosure: Design Without Snapshots

## 📋 Executive Summary

This document explains the **per-participant key, no-snapshot design** for group-based disclosure in the Chain of Product (CoP) system.

**Core Decision**: Use **current membership at disclosure time** instead of **cryptographically signed snapshots**.

---

## 🎯 Design Principles

### What We Implement

✅ **Per-Participant Keys**: Each group member receives an individually wrapped symmetric key  
✅ **Dynamic Membership**: Group composition can change over time  
✅ **Current Membership Query**: Each disclosure uses current members at that moment  
✅ **Immutable Audit**: Access records provide permanent disclosure history  
✅ **No Group Keys**: Never create a shared group encryption key  

### What We Explicitly Avoid

❌ **Signed Membership Snapshots**: Group Server does NOT sign membership lists  
❌ **Cryptographic Freezing**: Historical membership is NOT cryptographically provable  
❌ **Group Key Management**: No shared secrets for groups  
❌ **Historical Membership Tracking**: Group Server only knows current state  

---

## 🏗️ Architecture

### Component Responsibilities

```
┌─────────────────┐
│   Client        │
│ (Seller/Buyer)  │
└────────┬────────┘
         │ POST /api/access/group
         │ {txId, groupId, wrappedKeys}
         ▼
┌────────────────────────────────────┐
│   Transaction Server               │
│                                    │
│  1. Verify: Is requester           │
│     seller or buyer? (mTLS)        │
│                                    │
│  2. Fetch: Current members         │───┐
│     from Group Server              │   │
│                                    │   │
│  3. Validate: Client provided      │   │
│     keys for all members           │   │
│                                    │   │
│  4. Create: One Access record      │   │
│     per member                     │   │
└────────────────────────────────────┘   │
                                         │
                      GET /internal/groups/{id}/membership
                                         │
                                         ▼
                              ┌──────────────────────┐
                              │   Group Server       │
                              │  (Internal Only)     │
                              │                      │
                              │  Returns: Current    │
                              │  member list         │
                              └──────────────────────┘
```

### Key Data Flows

#### Individual Access (Existing)

```
Client → TX Server: POST /api/access
{
  txId: 123,
  sharedWith: "CN=CompanyA",
  wrappingBy: "CN=Seller",
  wrappedKey: "..."
}

TX Server creates: 1 Access record
```

#### Group Access (New)

```
Client → TX Server: POST /api/access/group
{
  txId: 123,
  groupId: "SUPPLIERS_EU",
  wrappedKeys: {
    "CN=CompanyA": "...",
    "CN=CompanyB": "...",
    "CN=CompanyC": "..."
  }
}

TX Server:
1. Fetches current members from Group Server
2. Validates wrappedKeys contains all members
3. Creates: 3 Access records (one per member)
```

---

## 🔐 Security Analysis

### Preserved Security Properties

| Property | Implementation | Evidence |
|----------|----------------|----------|
| **SR1: Confidentiality** | Each member gets individually wrapped key | RSA key wrapping per recipient |
| **SR2: Authentication** | Requester verified via mTLS | Certificate CN check |
| **SR3: Integrity** | Transaction signatures unchanged | Client-side signing |
| **SR4: Audit** | Immutable Access records | Database records with timestamps |

### Explicit Trade-offs

#### ✅ What We Gain

1. **Simplicity**: No key management for Group Server
2. **Flexibility**: Groups can evolve naturally
3. **Clear Audit Trail**: Access records show who got keys when
4. **No Complexity**: Avoid signature verification, key rotation

#### ⚠️ What We Lose

1. **Historical Proof**: Cannot cryptographically prove "who was in group X on date Y"
2. **Non-Repudiation**: Group Server could theoretically lie about past membership
3. **Forensic Completeness**: If Group Server is compromised, historical data is uncertain

---

## 🛡️ Threat Model

### Trust Assumptions

| Component | Trust Level | Rationale |
|-----------|-------------|-----------|
| **Transaction Server** | **Trusted** | Enforces all authorization; already handles plaintext |
| **Group Server** | **Trusted for current state** | Internal service; doesn't see transaction data |
| **Clients** | **Authenticated, not trusted** | mTLS proves identity; authorization checked |

### Attack Scenarios & Mitigations

#### Scenario 1: Client Claims False Group Membership

**Attack**: Malicious client sends wrappedKeys for arbitrary CNs.

**Mitigation**:
- Transaction Server fetches **current membership from Group Server**
- Only creates Access records for **verified current members**
- Client must be seller or buyer (verified via mTLS)

**Outcome**: ✅ Blocked

---

#### Scenario 2: Group Server Compromised (Returns False Membership)

**Attack**: Attacker controls Group Server, returns incorrect member list.

**Mitigation**:
- ⚠️ **Limited**: Group Server is trusted for current state
- Transaction Server creates Access records based on returned list
- **Audit trail exists**: Access records show what happened
- **Detection**: Compare Access records with expected membership

**Outcome**: ⚠️ Partial (detected but not prevented)

**Why This Is Acceptable**:
- Group Server is **internal only** (firewall protected)
- If Group Server is compromised, **Transaction Server likely also compromised**
- Access records provide **forensic evidence** of what occurred
- This is **equivalent to Transaction Server being compromised** (same trust boundary)

---

#### Scenario 3: Ex-Member Retains Access After Removal

**Attack**: Member is removed from group but can still decrypt past transactions.

**Mitigation**:
- ✅ **By Design**: This is expected behavior
- Access records are **immutable** (cryptographic audit)
- Removal only affects **future disclosures**
- **Documentation**: Clearly stated limitation

**Outcome**: ✅ Accepted trade-off

**Alternative**: Implement key rotation (future enhancement).

---

#### Scenario 4: Replay Attack (Old Membership List)

**Attack**: Attacker replays old membership response from Group Server.

**Mitigation**:
- Group Server returns **current state** (no timestamps)
- Transaction Server creates Access records **at current time**
- **Audit**: Access records show when disclosure occurred
- **Detection**: Discrepancy between Access records and expected members

**Outcome**: ⚠️ Detectable (not preventable without signatures)

**Why This Is Acceptable**:
- Requires **MITM between TX Server and Group Server** (internal network)
- If internal network is compromised, **larger security issues exist**
- Access records provide **forensic trail**

---

### Threat Summary

| Threat | Prevented | Detected | Accepted |
|--------|-----------|----------|----------|
| Client lies about membership | ✅ | ✅ | - |
| Group Server compromised | ❌ | ✅ | ✅ |
| Ex-member retains access | - | ✅ | ✅ |
| Replay attack (internal) | ❌ | ✅ | ✅ |

---

## 🔄 Comparison: Snapshots vs. No Snapshots

### With Signed Snapshots (Not Implemented)

**How It Would Work**:
1. Group Server signs membership list with timestamp
2. Transaction Server verifies signature
3. Signature stored with Access records
4. Historical membership cryptographically provable

**Advantages**:
- ✅ Non-repudiation of historical membership
- ✅ Group Server cannot lie undetected
- ✅ Forensic completeness

**Disadvantages**:
- ❌ Group Server needs private key management
- ❌ Signature verification overhead
- ❌ Key rotation complexity
- ❌ Clock synchronization requirements
- ❌ Does NOT prevent ex-member retention issue

**Why We Chose Not To**:
- **Trust Boundary**: If Group Server is compromised, TX Server likely is too
- **Complexity**: Adds significant code and operational overhead
- **Limited Benefit**: Doesn't solve revocation problem
- **Academic Clarity**: Simpler design easier to analyze

---

### Without Snapshots (Current Design)

**How It Works**:
1. Transaction Server queries current membership
2. Trusts Group Server response (internal service)
3. Creates Access records for current members
4. Audit via immutable database records

**Advantages**:
- ✅ Simple implementation
- ✅ No cryptographic overhead
- ✅ Easy to reason about
- ✅ Clear audit trail in Access records

**Disadvantages**:
- ⚠️ Historical membership not cryptographically provable
- ⚠️ Requires trust in Group Server

**Why This Is Sufficient**:
- Group Server is **internal only** (firewall protected)
- Access records provide **immutable disclosure history**
- **Same trust boundary** as Transaction Server
- Meets academic project goals with **explicit trade-offs**

---

## 📊 Audit & Accountability

### What Is Auditable

✅ **Who received access**: Access records show `sharedWith` CN  
✅ **When access was granted**: Access records have timestamps  
✅ **Who granted access**: Access records show `wrappingBy`  
✅ **Which transaction**: Access records link to `txId`  

### What Is NOT Auditable

❌ **Historical group composition**: Group Server doesn't track changes  
❌ **Cryptographic proof of membership**: No signatures on membership lists  
❌ **Revocation of past access**: Access records are immutable  

### Forensic Analysis

**Scenario**: "Was CompanyX a member of SUPPLIERS_EU on 2025-12-01?"

**Answer**:
1. Query Access records for SUPPLIERS_EU disclosures around that date
2. Check which CNs received access
3. **Limitation**: If no disclosure occurred, **no evidence exists**
4. **Limitation**: Group Server could have been modified **after the fact**

**Improvement** (future):
- Periodic snapshot exports signed by Group Server
- External audit log of group changes
- Integration with blockchain or append-only log

---

## 🚀 Operational Implications

### Deployment

**Critical**:
- Group Server MUST be on **internal network only**
- Firewall: Allow connections only from Transaction Server
- Use HTTPS for Group Server (optional but recommended)

**Network Topology**:
```
Internet ────▶ [Firewall] ────▶ Transaction Server (8443)
                                        │
                                        │ (Internal network)
                                        ▼
                                  Group Server (8445)
                                  [NOT exposed to internet]
```

### Group Management Workflow

**Adding a Member**:
1. Administrator calls: `POST /internal/groups/{id}/members`
2. Future disclosures include the new member
3. Past transactions **NOT shared** with new member

**Removing a Member**:
1. Administrator calls: `DELETE /internal/groups/{id}/members/{cn}`
2. Future disclosures exclude the removed member
3. Past Access records **remain valid** (member can still decrypt)

⚠️ **CRITICAL**: Removal is **NOT revocation**. Ex-members retain access to past data.

---

## 🔮 Future Enhancements

### Signed Snapshots (Optional Extension)

**If cryptographic proof becomes required**:

1. **Group Server Changes**:
   - Generate RSA keypair
   - Sign membership lists with timestamp
   - Return `{members: [...], signature: "...", timestamp: ...}`

2. **Transaction Server Changes**:
   - Verify signature before trusting membership
   - Store signed snapshot in Access records
   - Reject expired or invalid signatures

3. **Benefits**:
   - Historical membership cryptographically provable
   - Group Server cannot lie undetected

4. **Costs**:
   - Key management complexity
   - Clock synchronization required
   - Performance overhead (signature verification)

**See**: Previous implementation in `GROUP_IMPLEMENTATION_SUMMARY.md` for code examples.

---

### Key Rotation

**Problem**: Ex-members retain access to past transactions.

**Solution** (advanced):
1. Transaction Server generates **new symmetric key** for transaction
2. Re-encrypts transaction with new key
3. Wraps new key for **current members only**
4. Old keys still work (backward compatibility)

**Complexity**: High. Requires careful key management.

---

### Audit Log Export

**Problem**: No historical group membership tracking.

**Solution**:
1. Group Server maintains append-only audit log
2. Log entries: `{timestamp, action, groupId, memberCN, admin}`
3. Periodic export signed by Group Server
4. External verification possible

**Benefit**: Historical analysis without cryptographic snapshots.

---

## 📝 Summary

### Design Decision

**We implement group-based disclosure using**:
- ✅ Per-participant keys (no group keys)
- ✅ Current membership query (no snapshots)
- ✅ Immutable Access records (audit trail)

### Rationale

1. **Simplicity**: Easier to implement and reason about
2. **Sufficient Security**: Meets SR1-SR4 requirements
3. **Clear Trade-offs**: Explicitly documented limitations
4. **Trust Boundary**: Same as Transaction Server
5. **Academic Value**: Demonstrates design decisions and analysis

### When to Reconsider

**Use signed snapshots if**:
- Regulatory compliance requires cryptographic proof
- Group Server and Transaction Server have different trust levels
- Historical membership must be provable in disputes

**Current design is appropriate when**:
- Group Server is internal only
- Trust boundary includes both servers
- Access audit via database records is sufficient
- Simplicity is valued over cryptographic completeness

---

## 🔗 Related Documentation

- `group-server/README.md` - Group Server deployment guide
- `GROUP_IMPLEMENTATION_SUMMARY.md` - Previous snapshot-based design
- `AccessController.java` - Group disclosure implementation
- `GROUP_ARCHITECTURE.md` - Overall system architecture

---

**Document Status**: Complete  
**Last Updated**: 2025-12-17  
**Author**: Chain of Product Security Team
