# Group Server

Internal service for managing group memberships in the Chain of Product system.

## ⚠️ CRITICAL DEPLOYMENT NOTE

**This service MUST NOT be accessible to clients directly.**

- Deploy on internal network only
- Firewall: Allow connections only from Transaction Server IP
- No public internet exposure

## Design Philosophy

This is a **simple policy oracle** that answers: *"Who is currently in group X?"*

**It does NOT:**
- Sign membership lists
- Create cryptographic proofs
- Store historical snapshots
- Perform key wrapping
- Authenticate clients (assumes internal network)

**Security responsibilities belong to Transaction Server:**
- Authorization (verify requester is seller/buyer)
- Key wrapping (encrypt for each member)
- Audit (create Access records)

## Quick Start

### 1. Database Setup

```bash
# Create database
createdb groupserver_db

# Create user
createuser -P groupserver_user
```

### 2. Configure Environment

```bash
cp .env.example .env
# Edit .env with your database credentials
```

### 3. Run

```bash
mvn spring-boot:run
```

Server starts on port **8445**.

## API Endpoints

All endpoints are under `/internal/*` to emphasize internal-only access.

### Create Group

```http
POST /internal/groups
Content-Type: application/json

{
  "groupId": "SUPPLIERS_EU",
  "name": "European Suppliers",
  "description": "All verified EU suppliers",
  "initialMembers": ["CN=CompanyA", "CN=CompanyB", "CN=CompanyC"]
}
```

### Get Current Membership

```http
GET /internal/groups/{groupId}/membership
```

**Response:**
```json
{
  "groupId": "SUPPLIERS_EU",
  "name": "European Suppliers",
  "members": ["CN=CompanyA", "CN=CompanyB", "CN=CompanyC"]
}
```

This endpoint is used by Transaction Server during group disclosure.

### Add Member

```http
POST /internal/groups/{groupId}/members
Content-Type: application/json

{
  "memberCN": "CN=NewCompany"
}
```

### Remove Member

```http
DELETE /internal/groups/{groupId}/members/{memberCN}
```

**⚠️ SECURITY IMPLICATION:** This only affects future disclosures. Past Access records are NOT revoked.

## Security Model

### Trust Assumptions

1. **Internal Network**: Group Server runs on trusted internal network
2. **Transaction Server**: Only Transaction Server calls this service
3. **No Client Access**: Clients never contact Group Server directly

### What This Service Does NOT Provide

❌ **Cryptographic Proof**: Membership lists are NOT signed  
❌ **Historical Audit**: No tracking of past membership changes  
❌ **Revocation**: Removing members doesn't revoke past access  
❌ **Authorization**: Doesn't verify who can request membership info  

### Why No Signatures?

This design deliberately avoids signed membership snapshots because:

1. **Audit via Access Records**: Transaction Server creates immutable Access records for each disclosure
2. **Current Membership Only**: Each disclosure uses current members at that moment
3. **Simplicity**: Reduces complexity - no key management for Group Server
4. **Trust Boundary**: Transaction Server is already trusted to enforce authorization

**Trade-off:** Historical membership is not cryptographically provable. See `GROUP_DISCLOSURE_DESIGN.md` for full analysis.

## Database Schema

### Groups
```sql
CREATE TABLE groups (
    id SERIAL PRIMARY KEY,
    group_id VARCHAR(100) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    created_at TIMESTAMP NOT NULL
);
```

### Group Members
```sql
CREATE TABLE group_members (
    id SERIAL PRIMARY KEY,
    group_id BIGINT REFERENCES groups(id) ON DELETE CASCADE,
    member_cn VARCHAR(255) NOT NULL,
    added_at TIMESTAMP NOT NULL,
    UNIQUE(group_id, member_cn)
);
```

## Deployment

### Network Isolation

```bash
# Example iptables rule (Linux)
iptables -A INPUT -p tcp --dport 8445 -s <TRANSACTION_SERVER_IP> -j ACCEPT
iptables -A INPUT -p tcp --dport 8445 -j DROP
```

### Docker (Optional)

```dockerfile
FROM openjdk:17-jdk-slim
WORKDIR /app
COPY target/group-server-1.0.0.jar app.jar
EXPOSE 8445
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### Environment Variables

| Variable | Description |
|----------|-------------|
| `DB_URL` | PostgreSQL JDBC URL |
| `DB_USERNAME` | Database user |
| `DB_PASSWORD` | Database password |

## Monitoring

Check health:
```bash
curl http://localhost:8445/internal/groups
```

## See Also

- `GROUP_DISCLOSURE_DESIGN.md` - Complete security analysis
- Transaction Server `AccessController` - Group disclosure endpoint
