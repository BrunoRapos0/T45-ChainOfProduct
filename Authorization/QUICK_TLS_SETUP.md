# Quick TLS Setup Guide for Group Server

## Overview

This guide walks you through setting up mutual TLS for secure communication between Transaction Server and Group Server.

---

## Step-by-Step Setup

### 1. Generate Group Server Certificates

```bash
cd group-server
./setup-group-server-tls.sh
```

This creates:
- ✅ Certificate Authority (CA)
- ✅ Group Server HTTPS certificate  
- ✅ Truststore for client verification
- ✅ Transaction Server client certificate

**Output**: Certificates in `src/main/resources/certs/`

---

### 2. Configure Group Server Environment

```bash
# Copy environment template
cp .env.example .env

# Edit .env and add:
# DB_URL=jdbc:postgresql://localhost:5432/groupserver_db
# DB_USERNAME=groupserver_user
# DB_PASSWORD=your_password
# SSL_KEYSTORE_PASSWORD=GroupServerKeyPass123
# SSL_TRUSTSTORE_PASSWORD=GroupServerTrustPass123
```

---

### 3. Transfer Certificates to Transaction Server

```bash
# From group-server directory
cp src/main/resources/certs/clients/transaction-server-keystore.p12 \
   ../server/src/main/resources/certs/

cp src/main/resources/certs/ca/ca-cert.pem \
   ../server/src/main/resources/certs/groupserver-ca-cert.pem
```

---

### 4. Configure Transaction Server

Add to `server/.env`:

```bash
# Group Server connection
GROUPSERVER_URL=https://localhost:8445
GROUPSERVER_SSL_ENABLED=true
GROUPSERVER_CLIENT_KEYSTORE_PASSWORD=txserverpass123
```

---

### 5. Start Both Servers

**Terminal 1 - Group Server:**
```bash
cd group-server
mvn spring-boot:run
```

**Terminal 2 - Transaction Server:**
```bash
cd server
mvn spring-boot:run
```

---

### 6. Test mTLS Connection

```bash
cd group-server/src/main/resources/certs

# Test Group Server (should succeed with client cert)
curl --cert clients/transaction-server-cert.pem \
     --key clients/transaction-server-key.pem \
     --cacert ca/ca-cert.pem \
     https://localhost:8445/internal/groups

# Test without client cert (should FAIL)
curl https://localhost:8445/internal/groups
```

**Expected**: First command succeeds (200 OK), second fails (SSL error).

---

### 7. Test Group Disclosure Flow

Create a test group:

```bash
curl --cert clients/transaction-server-cert.pem \
     --key clients/transaction-server-key.pem \
     --cacert ca/ca-cert.pem \
     -X POST https://localhost:8445/internal/groups \
     -H "Content-Type: application/json" \
     -d '{
       "groupId": "TEST_GROUP",
       "name": "Test Group",
       "initialMembers": ["CN=TestUser"]
     }'
```

Test group disclosure from Transaction Server:

```bash
# (Requires valid seller/buyer client certificate)
curl --cert your-seller-cert.pem \
     --key your-seller-key.pem \
     --cacert server-ca-cert.pem \
     -X POST https://localhost:8443/api/access/group \
     -H "Content-Type: application/json" \
     -d '{
       "txId": 1,
       "groupId": "TEST_GROUP",
       "wrappedKeys": {"CN=TestUser": "test-wrapped-key"}
     }'
```

---

## Troubleshooting

### "Unable to find valid certification path"

**Problem**: Transaction Server can't verify Group Server certificate.

**Solution**:
```bash
# Verify CA cert exists in Transaction Server
ls server/src/main/resources/certs/groupserver-ca-cert.pem

# If missing, copy it:
cp group-server/src/main/resources/certs/ca/ca-cert.pem \
   server/src/main/resources/certs/groupserver-ca-cert.pem
```

---

### "Peer not authenticated"

**Problem**: Transaction Server doesn't have valid client certificate.

**Solution**:
```bash
# Verify client keystore exists
ls server/src/main/resources/certs/transaction-server-keystore.p12

# Verify password in server/.env
grep GROUPSERVER_CLIENT_KEYSTORE_PASSWORD server/.env
```

---

### Connection Refused

**Problem**: Group Server not running or wrong URL.

**Solution**:
```bash
# Check Group Server is running
curl -k https://localhost:8445/internal/groups

# Check groupserver.url in server/src/main/resources/application.properties
grep groupserver.url server/src/main/resources/application.properties
```

---

### SSL Disabled Warning

**Problem**: See "Group Server SSL is DISABLED" in logs.

**Solution**:
```bash
# Add to server/.env
GROUPSERVER_SSL_ENABLED=true
```

---

## Security Checklist

- [x] Group Server requires client certificates (mTLS)
- [x] Transaction Server has valid client certificate
- [x] CA certificates properly configured
- [x] Passwords stored in .env (not committed to git)
- [ ] Firewall configured to allow only Transaction Server IP
- [ ] Production: Change default passwords
- [ ] Production: Use proper certificate management

---

## Files Created

### Group Server (`group-server/src/main/resources/certs/`)

```
certs/
├── ca/
│   ├── ca-cert.pem                         # CA public cert
│   └── ca-key.pem                          # CA private key
├── groupserver.p12                         # Server keystore
├── groupserver_truststore.jks              # Client verification truststore
└── clients/
    └── transaction-server-keystore.p12     # TX Server client cert
```

### Transaction Server (`server/src/main/resources/certs/`)

```
certs/
├── transaction-server-keystore.p12   # Client cert for Group Server
└── groupserver-ca-cert.pem           # CA cert to verify Group Server
```

---

## Next Steps

1. ✅ **Verify both servers start without errors**
2. ✅ **Test mTLS connection with curl**
3. ✅ **Test group disclosure flow**
4. **Configure firewall rules** (see group-server/MUTUAL_TLS_SETUP.md)
5. **Review security settings** before production deployment

---

## Quick Reference

| Component | Port | Protocol | Client Auth |
|-----------|------|----------|-------------|
| Group Server | 8445 | HTTPS | Required (mTLS) |
| Transaction Server | 8443 | HTTPS | Required (mTLS) |

**Group Server URL**: `https://localhost:8445`  
**Transaction Server URL**: `https://localhost:8443`

---

For detailed configuration and troubleshooting, see:
- [MUTUAL_TLS_SETUP.md](MUTUAL_TLS_SETUP.md) - Complete mTLS guide
- [GROUP_README.md](GROUP_README.md) - Architecture overview
