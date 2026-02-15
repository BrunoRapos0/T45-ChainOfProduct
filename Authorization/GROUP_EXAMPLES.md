# Group-Based Disclosure: Examples & Usage Guide

## 🎯 Quick Start

This guide provides practical examples for using the group-based disclosure feature.

---

## 📋 Prerequisites

1. **Group Server** running on port 8445
2. **Transaction Server** running on port 8443
3. **PostgreSQL** databases configured for both servers
4. **mTLS certificates** for client authentication

---

## 🔄 Complete Workflow Example

### Scenario

**Actors**:
- **SellerCorp** (CN=SellerCorp) - Seller of product transaction #123
- **BuyerCorp** (CN=BuyerCorp) - Buyer of product transaction #123
- **SUPPLIERS_EU** group with members:
  - CN=CompanyA
  - CN=CompanyB
  - CN=CompanyC

**Goal**: SellerCorp wants to share transaction #123 with all EU suppliers.

---

## Step-by-Step Flow

### Step 1: Create Group (Administrator)

**Who**: System administrator (internal operation)

```bash
curl -X POST http://localhost:8445/internal/groups \
  -H "Content-Type: application/json" \
  -d '{
    "groupId": "SUPPLIERS_EU",
    "name": "European Suppliers",
    "description": "Verified EU suppliers for supply chain transparency",
    "initialMembers": [
      "CN=CompanyA",
      "CN=CompanyB",
      "CN=CompanyC"
    ]
  }'
```

**Response**:
```json
{
  "id": 1,
  "groupId": "SUPPLIERS_EU",
  "name": "European Suppliers",
  "description": "Verified EU suppliers for supply chain transparency",
  "createdAt": "2025-12-17T10:00:00",
  "members": [
    {
      "id": 1,
      "memberCN": "CN=CompanyA",
      "addedAt": "2025-12-17T10:00:00"
    },
    {
      "id": 2,
      "memberCN": "CN=CompanyB",
      "addedAt": "2025-12-17T10:00:00"
    },
    {
      "id": 3,
      "memberCN": "CN=CompanyC",
      "addedAt": "2025-12-17T10:00:00"
    }
  ]
}
```

---

### Step 2: Client Prepares for Disclosure

**Who**: SellerCorp (client application)

```java
// Pseudocode for client-side preparation

// 1. Fetch current group membership (via Transaction Server or separate endpoint)
String groupId = "SUPPLIERS_EU";
List<String> members = fetchGroupMembers(groupId);
// Returns: ["CN=CompanyA", "CN=CompanyB", "CN=CompanyC"]

// 2. Load transaction symmetric key
byte[] txSymmetricKey = loadTransactionKey(123);

// 3. Wrap symmetric key for each member
Map<String, String> wrappedKeys = new HashMap<>();

for (String memberCN : members) {
    // Load member's RSA public key from certificate
    PublicKey memberPublicKey = loadPublicKey(memberCN);
    
    // Wrap symmetric key using RSA-OAEP
    Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
    cipher.init(Cipher.WRAP_MODE, memberPublicKey);
    byte[] wrappedKey = cipher.wrap(new SecretKeySpec(txSymmetricKey, "AES"));
    
    // Base64 encode for JSON transport
    String wrappedKeyBase64 = Base64.getEncoder().encodeToString(wrappedKey);
    wrappedKeys.put(memberCN, wrappedKeyBase64);
}

// wrappedKeys now contains:
// {
//   "CN=CompanyA": "iJKLMN...base64...",
//   "CN=CompanyB": "oPQRST...base64...",
//   "CN=CompanyC": "uVWXYZ...base64..."
// }
```

---

### Step 3: Client Requests Group Disclosure

**Who**: SellerCorp

```bash
curl --cert seller.pem --key seller-key.pem --cacert ca.pem \
  -X POST https://localhost:8443/api/access/group \
  -H "Content-Type: application/json" \
  -d '{
    "txId": 123,
    "groupId": "SUPPLIERS_EU",
    "wrappedKeys": {
      "CN=CompanyA": "iJKLMNOPQRSTUVWXYZ...base64-wrapped-key-1...",
      "CN=CompanyB": "oPQRSTUVWXYZ123456...base64-wrapped-key-2...",
      "CN=CompanyC": "uVWXYZ789ABCDEFGHI...base64-wrapped-key-3..."
    }
  }'
```

**What Happens** (Transaction Server):

1. ✅ Extract CN from mTLS certificate → `CN=SellerCorp`
2. ✅ Verify SellerCorp is seller or buyer of transaction #123
3. ✅ Fetch current members from Group Server → `[CN=CompanyA, CN=CompanyB, CN=CompanyC]`
4. ✅ Validate all members have wrapped keys
5. ✅ Create 3 Access records:

```sql
INSERT INTO access (tx_id, shared_with, wrapping_by, wrapped_key) VALUES
  (123, 'CN=CompanyA', 'CN=SellerCorp', 'iJKLMNOP...'),
  (123, 'CN=CompanyB', 'CN=SellerCorp', 'oPQRSTUV...'),
  (123, 'CN=CompanyC', 'CN=SellerCorp', 'uVWXYZ78...');
```

**Response**:
```json
[
  {
    "id": 101,
    "txId": 123,
    "sharedWith": "CN=CompanyA",
    "wrappingBy": "CN=SellerCorp",
    "wrappedKey": "iJKLMNOP..."
  },
  {
    "id": 102,
    "txId": 123,
    "sharedWith": "CN=CompanyB",
    "wrappingBy": "CN=SellerCorp",
    "wrappedKey": "oPQRSTUV..."
  },
  {
    "id": 103,
    "txId": 123,
    "sharedWith": "CN=CompanyC",
    "wrappingBy": "CN=SellerCorp",
    "wrappedKey": "uVWXYZ78..."
  }
]
```

---

### Step 4: Member Accesses Transaction

**Who**: CompanyA (group member)

```bash
# CompanyA requests transaction #123
curl --cert companyA.pem --key companyA-key.pem --cacert ca.pem \
  https://localhost:8443/api/documents/123?identity=CN=CompanyA
```

**Transaction Server**:
1. Verifies CompanyA certificate via mTLS
2. Queries Access records: `WHERE tx_id=123 AND shared_with='CN=CompanyA'`
3. Finds Access record #101
4. Returns encrypted document + wrapped key

**Response**:
```json
{
  "txId": 123,
  "seller": "CN=SellerCorp",
  "buyer": "CN=BuyerCorp",
  "encryptedData": "U2FsdGVkX1...encrypted-transaction-data...",
  "wrappedKey": "iJKLMNOP...wrapped-key-for-CompanyA..."
}
```

**CompanyA Decrypts**:
```java
// 1. Unwrap symmetric key using CompanyA's private key
Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
cipher.init(Cipher.UNWRAP_MODE, companyAPrivateKey);
Key txSymmetricKey = cipher.unwrap(
    Base64.getDecoder().decode(wrappedKey),
    "AES",
    Cipher.SECRET_KEY
);

// 2. Decrypt transaction data
Cipher aesCipher = Cipher.getInstance("AES/GCM/NoPadding");
aesCipher.init(Cipher.DECRYPT_MODE, txSymmetricKey, gcmParams);
byte[] plaintext = aesCipher.doFinal(encryptedData);

// CompanyA now has access to transaction details
```

---

## 🔄 Sequence Diagrams

### Group Disclosure Flow

```
┌─────────┐        ┌──────────────┐        ┌──────────┐        ┌────────────┐
│ Seller  │        │ Transaction  │        │  Group   │        │ Database   │
│ Client  │        │   Server     │        │  Server  │        │ (Access)   │
└────┬────┘        └──────┬───────┘        └────┬─────┘        └─────┬──────┘
     │                    │                     │                    │
     │ 1. POST /api/access/group               │                    │
     │    {txId, groupId, wrappedKeys}         │                    │
     ├───────────────────>│                     │                    │
     │                    │                     │                    │
     │                    │ 2. Verify mTLS      │                    │
     │                    │    CN=SellerCorp    │                    │
     │                    │                     │                    │
     │                    │ 3. Verify seller/buyer                   │
     │                    │    (query Document) │                    │
     │                    │                     │                    │
     │                    │ 4. GET /internal/groups/SUPPLIERS_EU/membership
     │                    ├────────────────────>│                    │
     │                    │                     │                    │
     │                    │ 5. Return members   │                    │
     │                    │    [CN=A, CN=B, CN=C]                    │
     │                    │<────────────────────┤                    │
     │                    │                     │                    │
     │                    │ 6. Validate wrappedKeys                  │
     │                    │    (all members present)                 │
     │                    │                     │                    │
     │                    │ 7. Create Access(123, CN=A, SellerCorp, key_A)
     │                    ├────────────────────────────────────────>│
     │                    │                     │                    │
     │                    │ 8. Create Access(123, CN=B, SellerCorp, key_B)
     │                    ├────────────────────────────────────────>│
     │                    │                     │                    │
     │                    │ 9. Create Access(123, CN=C, SellerCorp, key_C)
     │                    ├────────────────────────────────────────>│
     │                    │                     │                    │
     │ 10. Return created Access records        │                    │
     │    [Access#101, Access#102, Access#103]  │                    │
     │<───────────────────┤                     │                    │
     │                    │                     │                    │
```

---

### Member Access Flow

```
┌──────────┐        ┌──────────────┐        ┌────────────┐
│ CompanyA │        │ Transaction  │        │ Database   │
│  Client  │        │   Server     │        │ (Access)   │
└────┬─────┘        └──────┬───────┘        └─────┬──────┘
     │                     │                      │
     │ 1. GET /api/documents/123?identity=CN=CompanyA
     ├────────────────────>│                      │
     │                     │                      │
     │                     │ 2. Verify mTLS       │
     │                     │    CN=CompanyA       │
     │                     │                      │
     │                     │ 3. Query Access      │
     │                     │    WHERE tx_id=123   │
     │                     │    AND shared_with='CN=CompanyA'
     │                     ├─────────────────────>│
     │                     │                      │
     │                     │ 4. Return Access#101 │
     │                     │<─────────────────────┤
     │                     │                      │
     │ 5. Return document + wrappedKey            │
     │<────────────────────┤                      │
     │                     │                      │
     │ 6. Decrypt locally  │                      │
     │    using private key│                      │
     │                     │                      │
```

---

## 🧪 Testing Scenarios

### Test 1: Successful Group Disclosure

```bash
# Setup
curl -X POST http://localhost:8445/internal/groups \
  -H "Content-Type: application/json" \
  -d '{"groupId": "TEST_GROUP", "name": "Test", "initialMembers": ["CN=A", "CN=B"]}'

# Disclosure
curl --cert seller.pem --key seller-key.pem --cacert ca.pem \
  -X POST https://localhost:8443/api/access/group \
  -H "Content-Type: application/json" \
  -d '{
    "txId": 1,
    "groupId": "TEST_GROUP",
    "wrappedKeys": {
      "CN=A": "key_A_wrapped",
      "CN=B": "key_B_wrapped"
    }
  }'

# Expected: 201 Created with 2 Access records
```

---

### Test 2: Missing Wrapped Key

```bash
# Disclosure with only 1 wrapped key (group has 2 members)
curl --cert seller.pem --key seller-key.pem --cacert ca.pem \
  -X POST https://localhost:8443/api/access/group \
  -H "Content-Type: application/json" \
  -d '{
    "txId": 1,
    "groupId": "TEST_GROUP",
    "wrappedKeys": {
      "CN=A": "key_A_wrapped"
    }
  }'

# Expected: 400 Bad Request
# Message: "Missing wrapped key for member: CN=B"
```

---

### Test 3: Unauthorized Disclosure

```bash
# Non-seller, non-buyer tries to grant access
curl --cert attacker.pem --key attacker-key.pem --cacert ca.pem \
  -X POST https://localhost:8443/api/access/group \
  -H "Content-Type: application/json" \
  -d '{
    "txId": 1,
    "groupId": "TEST_GROUP",
    "wrappedKeys": {"CN=A": "...", "CN=B": "..."}
  }'

# Expected: 403 Forbidden
# Message: "Only seller or buyer can grant access"
```

---

### Test 4: Group Not Found

```bash
curl --cert seller.pem --key seller-key.pem --cacert ca.pem \
  -X POST https://localhost:8443/api/access/group \
  -H "Content-Type: application/json" \
  -d '{
    "txId": 1,
    "groupId": "NONEXISTENT_GROUP",
    "wrappedKeys": {}
  }'

# Expected: 400 Bad Request
# Message: "Group not found or unreachable: NONEXISTENT_GROUP"
```

---

### Test 5: Member Added After Disclosure

```bash
# Initial disclosure to group with 2 members
curl --cert seller.pem --key seller-key.pem --cacert ca.pem \
  -X POST https://localhost:8443/api/access/group \
  -d '{"txId": 1, "groupId": "TEST_GROUP", "wrappedKeys": {"CN=A": "...", "CN=B": "..."}}'

# Add new member
curl -X POST http://localhost:8445/internal/groups/TEST_GROUP/members \
  -d '{"memberCN": "CN=C"}'

# CN=C tries to access transaction #1
curl --cert companyC.pem --key companyC-key.pem --cacert ca.pem \
  https://localhost:8443/api/documents/1?identity=CN=C

# Expected: 403 Forbidden (no Access record exists for CN=C)
```

---

### Test 6: Member Removed After Disclosure

```bash
# Disclosure to group with 2 members
curl --cert seller.pem --key seller-key.pem --cacert ca.pem \
  -X POST https://localhost:8443/api/access/group \
  -d '{"txId": 1, "groupId": "TEST_GROUP", "wrappedKeys": {"CN=A": "...", "CN=B": "..."}}'

# Remove CN=B from group
curl -X DELETE http://localhost:8445/internal/groups/TEST_GROUP/members/CN=B

# CN=B tries to access transaction #1
curl --cert companyB.pem --key companyB-key.pem --cacert ca.pem \
  https://localhost:8443/api/documents/1?identity=CN=B

# Expected: 200 OK (Access record still exists!)
# ⚠️ This demonstrates that removal does NOT revoke past access
```

---

## 📊 Audit Queries

### Query 1: Who Has Access to Transaction?

```sql
SELECT shared_with, wrapping_by, id
FROM access
WHERE tx_id = 123
ORDER BY shared_with;
```

**Result**:
```
shared_with       | wrapping_by    | id
------------------+----------------+-----
CN=BuyerCorp      | CN=SellerCorp  | 1
CN=CompanyA       | CN=SellerCorp  | 101
CN=CompanyB       | CN=SellerCorp  | 102
CN=CompanyC       | CN=SellerCorp  | 103
```

**Interpretation**: Transaction #123 was shared with buyer + 3 group members.

---

### Query 2: Group Disclosures by SellerCorp

```sql
SELECT tx_id, COUNT(*) as member_count, MIN(id) as first_access_id
FROM access
WHERE wrapping_by = 'CN=SellerCorp'
  AND shared_with LIKE 'CN=Company%'
GROUP BY tx_id
HAVING COUNT(*) > 1
ORDER BY first_access_id;
```

**Result**:
```
tx_id | member_count | first_access_id
------+--------------+----------------
123   | 3            | 101
```

**Interpretation**: Transaction #123 was disclosed to a group (3 members).

---

### Query 3: Detect Group Disclosure Pattern

```sql
-- Find transactions shared with multiple recipients at the same time
WITH disclosure_times AS (
  SELECT tx_id, wrapping_by, COUNT(*) as recipients
  FROM access
  WHERE wrapping_by = 'CN=SellerCorp'
  GROUP BY tx_id, wrapping_by
  HAVING COUNT(*) > 1
)
SELECT * FROM disclosure_times;
```

---

## 🔧 Troubleshooting

### Problem: "Group not found"

**Symptoms**: 400 Bad Request when calling `/api/access/group`

**Diagnosis**:
```bash
# Check if group exists
curl http://localhost:8445/internal/groups/SUPPLIERS_EU/membership
```

**Solutions**:
1. Create group first via `/internal/groups`
2. Check Group Server is running on port 8445
3. Verify `groupserver.url` in Transaction Server config

---

### Problem: "Missing wrapped key for member"

**Symptoms**: 400 Bad Request with specific member CN

**Diagnosis**:
- Group membership changed between client preparation and disclosure
- Client didn't fetch latest membership

**Solution**:
- Fetch current membership immediately before wrapping keys
- Handle race condition by catching error and retrying

---

### Problem: Removed member can still access

**Symptoms**: Deleted group member can decrypt transaction

**Diagnosis**: **Expected behavior** - removal doesn't revoke past access

**Explanation**:
- Access records are immutable (audit requirement)
- Removal only affects future disclosures
- This is a documented limitation

**Mitigation** (future):
- Implement key rotation
- Re-encrypt transaction with new key
- Share only with current members

---

## 📚 Related Documentation

- [GROUP_DISCLOSURE_DESIGN.md](GROUP_DISCLOSURE_DESIGN.md) - Security analysis
- [group-server/README.md](group-server/README.md) - Group Server deployment
- [server/README.md](server/README.md) - Transaction Server setup

---

**Last Updated**: 2025-12-17  
**Version**: 1.0
