# Production SSL/TLS Setup Guide for Private Network

## Overview

For production deployment on a private network, you need proper certificate management and security hardening beyond development self-signed certificates.


---

## Quick Start Guide (What Actually Worked)

### Prerequisites
- PostgreSQL 17 installed on database VM (192.168.0.100)
- Spring Boot server on application VM
- Both VMs on same private network (192.168.0.x/24)

### Step 1: PostgreSQL Configuration

**Copy configuration files to PostgreSQL:**
```bash
# Copy pre-configured files from project to PostgreSQL directory
sudo cp /home/caraboka/SIRS/T45-ChainOfProduct/postgresql.conf /etc/postgresql/17/main/postgresql.conf
sudo cp /home/caraboka/SIRS/T45-ChainOfProduct/pg_hba.conf /etc/postgresql/17/main/pg_hba.conf
```

**Key settings in postgresql.conf:**
- `listen_addresses = '*'` - Accept connections from any interface
- `ssl = on` - Enable SSL/TLS
- `ssl_cert_file = '/etc/postgresql/17/main/server.crt'`
- `ssl_key_file = '/etc/postgresql/17/main/server.key'`
- `ssl_ca_file = '/etc/postgresql/17/main/root.crt'`
- `ssl_min_protocol_version = 'TLSv1.2'`
- `ssl_ciphers = 'HIGH:MEDIUM:+3DES:!aNULL'`

**Key settings in pg_hba.conf:**
```
# Require SSL for all TCP/IP connections
hostssl all all 127.0.0.1/32 scram-sha-256
hostssl all all ::1/128 scram-sha-256
hostssl all all 0.0.0.0/0 scram-sha-256
hostssl all all ::/0 scram-sha-256

# Deny non-SSL connections
hostnossl all all all reject
```

**Create the database:**
```bash
sudo -u postgres createdb chainofproduct
```

**Generate SSL certificates for PostgreSQL:**
```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs

# Create CA (if not exists)
mkdir -p ca
openssl genrsa -aes256 -out ca/ca-key.pem 4096
openssl req -new -x509 -days 3650 -key ca/ca-key.pem -sha256 -out ca/ca-cert.pem \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=ChainOfProduct-CA"

# Generate PostgreSQL server certificates
sudo openssl genrsa -out /etc/postgresql/17/main/server.key 2048
sudo openssl req -new -key /etc/postgresql/17/main/server.key \
  -out /tmp/postgres.csr \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=postgres-server"
sudo openssl x509 -req -in /tmp/postgres.csr -CA ca/ca-cert.pem -CAkey ca/ca-key.pem \
  -CAcreateserial -out /tmp/server.crt -days 365 -sha256
sudo mv /tmp/server.crt /etc/postgresql/17/main/server.crt
sudo cp ca/ca-cert.pem /etc/postgresql/17/main/root.crt

# Set correct permissions
sudo chmod 600 /etc/postgresql/17/main/server.key
sudo chmod 644 /etc/postgresql/17/main/server.crt
sudo chmod 644 /etc/postgresql/17/main/root.crt
sudo chown postgres:postgres /etc/postgresql/17/main/server.*
sudo chown postgres:postgres /etc/postgresql/17/main/root.crt

# Clean up
sudo rm /tmp/postgres.csr
```

**Restart PostgreSQL:**
```bash
sudo systemctl restart postgresql
sudo systemctl status postgresql

# Verify SSL is enabled
sudo -u postgres psql -c "SHOW ssl;"
```

### Step 2: Spring Boot Configuration

**application.properties settings:**
```properties
# HTTPS Configuration
server.port=8443
server.ssl.enabled=true
server.ssl.key-store=classpath:certs/server-keystore.p12
server.ssl.key-store-password=${SSL_KEYSTORE_PASSWORD:ChainOfProductT45Server}
server.ssl.key-store-type=PKCS12
server.ssl.key-alias=tomcat

# PostgreSQL Connection with SSL
spring.datasource.url=jdbc:postgresql://localhost:5432/chainofproduct?user=postgres&password=postgres&ssl=true&sslmode=require
spring.datasource.hikari.data-source-properties.sslfactory=org.postgresql.ssl.NonValidatingFactory
```

**Generate Spring Boot keystore (if not exists):**
```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs

# Generate server private key
openssl genrsa -out server-key.pem 2048

# Create CSR
openssl req -new -key server-key.pem -out server.csr \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=chainofproduct-server"

# Sign with CA
openssl x509 -req -in server.csr -CA ca/ca-cert.pem -CAkey ca/ca-key.pem \
  -CAcreateserial -out server-cert.pem -days 365 -sha256

# Create PKCS12 keystore
openssl pkcs12 -export -in server-cert.pem -inkey server-key.pem \
  -out server-keystore.p12 -name tomcat -CAfile ca/ca-cert.pem -caname root
# Password: ChainOfProductT45Server

# Clean up
rm server.csr
```

**Run the server:**
```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server
source .env
mvn clean spring-boot:run
```

### Step 3: Verification

**Test Spring Boot HTTPS:**
```bash
curl -k https://localhost:8443/api/documents/accessible?publicKey=test
```

**Test PostgreSQL SSL connection:**
```bash
psql "host=localhost port=5432 dbname=chainofproduct user=postgres sslmode=require" -c "SHOW ssl;"
```

**Expected result:** Both connections should work with SSL enabled.

---

## Important Notes from Deployment

### What Worked
1. **PostgreSQL listening on all interfaces** (`listen_addresses = '*'`) - Required for remote connections
2. **SSL required for all TCP connections** in pg_hba.conf - Security enforced
3. **NonValidatingFactory for Spring Boot** - Allows connection without client certificate validation
4. **Default keystore password in application.properties** - `${SSL_KEYSTORE_PASSWORD:ChainOfProductT45Server}` with fallback
5. **Same CA for both PostgreSQL and Spring Boot** - Simplified certificate management
6. **localhost connection from Spring Boot to PostgreSQL** - Both on same VM worked best

### Common Issues Solved
- **Connection refused**: Ensure `listen_addresses = '*'` is uncommented
- **SSL handshake failure**: Use `sslmode=require` with NonValidatingFactory for development
- **Keystore password incorrect**: Use environment variable or match the password used during keystore creation
- **Database doesn't exist**: Run `sudo -u postgres createdb chainofproduct`
- **Permission denied on certificates**: Ensure `chmod 600` for .key files and `chown postgres:postgres`

---

## Part 1: Create Internal Certificate Authority (CA)

### Step 1: Generate CA Private Key (Password Protected)

```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs
mkdir -p ca

# Generate 4096-bit RSA key with AES-256 encryption
openssl genrsa -aes256 -out ca/ca-key.pem 4096
# Enter a strong password and store it securely!
```

### Step 2: Create CA Certificate

```bash
openssl req -new -x509 -days 3650 -key ca/ca-key.pem -sha256 -out ca/ca-cert.pem \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=ChainOfProduct-CA"
# Enter the CA key password when prompted
```

### Step 3: Protect CA Files

```bash
chmod 600 ca/ca-key.pem
chmod 644 ca/ca-cert.pem
```

**⚠️ CRITICAL**: Store `ca-key.pem` and its password in a secure location (password manager, vault, encrypted drive). This key signs all your certificates!

---

## Part 2: Generate Server Certificates Signed by CA

### For Spring Boot HTTPS Server:

```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs

# 1. Generate server private key
openssl genrsa -out server-key.pem 2048

# 2. Create certificate signing request (CSR)
openssl req -new -key server-key.pem -out server.csr \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=chainofproduct-server"

# 3. Sign with your CA
openssl x509 -req -in server.csr -CA ca/ca-cert.pem -CAkey ca/ca-key.pem \
  -CAcreateserial -out server-cert.pem -days 365 -sha256
# Enter CA password

# 4. Create PKCS12 keystore for Spring Boot
openssl pkcs12 -export -in server-cert.pem -inkey server-key.pem \
  -out server-keystore.p12 -name tomcat -CAfile ca/ca-cert.pem -caname root
# Set a strong password (not 'changeit'!)

# 5. Clean up CSR
rm server.csr
```

### For PostgreSQL Server:

```bash
# 1. Generate PostgreSQL server key
sudo openssl genrsa -out /etc/postgresql/17/main/server.key 2048

# 2. Create CSR
sudo openssl req -new -key /etc/postgresql/17/main/server.key \
  -out /tmp/postgres.csr \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=postgres-server"

# 3. Sign with CA
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs
sudo openssl x509 -req -in /tmp/postgres.csr -CA ca/ca-cert.pem -CAkey ca/ca-key.pem \
  -CAcreateserial -out /tmp/server.crt -days 365 -sha256
# Enter CA password

# 4. Move certificate and set permissions
sudo mv /tmp/server.crt /etc/postgresql/17/main/server.crt
sudo cp ca/ca-cert.pem /etc/postgresql/17/main/root.crt
sudo chmod 600 /etc/postgresql/17/main/server.key
sudo chmod 644 /etc/postgresql/17/main/server.crt
sudo chmod 644 /etc/postgresql/17/main/root.crt
sudo chown postgres:postgres /etc/postgresql/17/main/server.*
sudo chown postgres:postgres /etc/postgresql/17/main/root.crt

# 5. Clean up
sudo rm /tmp/postgres.csr
```

---

## Part 3: Configure Spring Boot for Production

### Update `application.properties`:

```properties
# HTTPS Configuration - PRODUCTION
server.port=8443
server.ssl.enabled=true
server.ssl.key-store=classpath:certs/server-keystore.p12
server.ssl.key-store-password=${SSL_KEYSTORE_PASSWORD:ChainOfProductT45Server}  # From environment variable with fallback
server.ssl.key-store-type=PKCS12
server.ssl.key-alias=tomcat
server.ssl.protocol=TLS
server.ssl.enabled-protocols=TLSv1.3
server.ssl.ciphers=TLS_AES_128_GCM_SHA256,TLS_AES_256_GCM_SHA384,TLS_CHACHA20_POLY1305_SHA256

# Require client to use HTTPS
server.ssl.client-auth=none  # Or 'need' for mutual TLS

# PostgreSQL SSL - PRODUCTION
spring.datasource.url=jdbc:postgresql://localhost:5432/chainofproduct?user=postgres&password=postgres&ssl=true&sslmode=require
spring.datasource.hikari.data-source-properties.sslfactory=org.postgresql.ssl.NonValidatingFactory
# For full certificate validation, use:
# spring.datasource.url=jdbc:postgresql://localhost:5432/chainofproduct?ssl=true&sslmode=verify-ca&sslcert=classpath:certs/client-cert.pem&sslkey=classpath:certs/client-key.pem&sslrootcert=classpath:certs/ca/ca-cert.pem
# spring.datasource.username=${DB_USERNAME}  # From environment variable
# spring.datasource.password=${DB_PASSWORD}  # From environment variable

# Remove development settings
# spring.datasource.hikari.data-source-properties.sslfactory=org.postgresql.ssl.NonValidatingFactory  # DELETE THIS for production
```

---

## Part 4: PostgreSQL Configuration for Production

### Edit `/etc/postgresql/17/main/postgresql.conf`:

**IMPORTANT**: Ensure PostgreSQL accepts remote connections by uncommenting and setting:

```properties
listen_addresses = '*'  # Accept connections from any network interface
port = 5432
ssl = on
ssl_cert_file = '/etc/postgresql/17/main/server.crt'
ssl_key_file = '/etc/postgresql/17/main/server.key'
ssl_ca_file = '/etc/postgresql/17/main/root.crt'
ssl_ciphers = 'HIGH:MEDIUM:+3DES:!aNULL'
ssl_prefer_server_ciphers = on
ssl_min_protocol_version = 'TLSv1.2'
```

**Quick Setup** - Copy pre-configured file:
```bash
sudo cp /home/caraboka/SIRS/T45-ChainOfProduct/postgresql.conf /etc/postgresql/17/main/postgresql.conf
```

### Edit `/etc/postgresql/17/main/pg_hba.conf`:

```
# TYPE  DATABASE        USER            ADDRESS                 METHOD

# Local Unix socket connections
local   all             postgres                                peer
local   all             all                                     peer

# Require SSL for all TCP/IP connections - PRODUCTION
hostssl all             all             127.0.0.1/32            scram-sha-256
hostssl all             all             ::1/128                 scram-sha-256
hostssl all             all             0.0.0.0/0               scram-sha-256
hostssl all             all             ::/0                    scram-sha-256

# Deny non-SSL connections - PRODUCTION
hostnossl all           all             all                     reject
```

**Quick Setup** - Copy pre-configured file:
```bash
sudo cp /home/caraboka/SIRS/T45-ChainOfProduct/pg_hba.conf /etc/postgresql/17/main/pg_hba.conf
```

### Create the Database:

```bash
sudo -u postgres createdb chainofproduct
```

### Restart PostgreSQL:

```bash
sudo systemctl restart postgresql
sudo systemctl status postgresql

# Verify SSL is enabled
sudo -u postgres psql -c "SHOW ssl;"
# Expected output: on
```

---

## Part 5: Environment Variables (Production)

Create `/home/caraboka/SIRS/T45-ChainOfProduct/server/.env` (DO NOT commit to Git):

```bash
# Spring Boot SSL
SSL_KEYSTORE_PASSWORD=your-strong-password-here

# Database Credentials
DB_USERNAME=chainofproduct_user
DB_PASSWORD=your-strong-db-password-here

# Optional: CA Password (if needed for operations)
CA_PASSWORD=your-ca-password-here
```

Load in your startup script:

```bash
export $(cat /path/to/.env | xargs)
mvn spring-boot:run
```

Or use Docker secrets, Kubernetes secrets, or HashiCorp Vault for better security.

---

## Part 6: Client Setup

### Distribute CA Certificate to Clients

Every client machine needs to trust your CA:

```bash
# Copy ca-cert.pem to client machines
scp ca/ca-cert.pem client-machine:/path/to/certs/

# On client machine - import to Java truststore
keytool -importcert -alias chainofproduct-ca \
  -file /path/to/certs/ca-cert.pem \
  -keystore $JAVA_HOME/lib/security/cacerts \
  -storepass changeit -noprompt

# Or create custom truststore
keytool -importcert -alias chainofproduct-ca \
  -file /path/to/certs/ca-cert.pem \
  -keystore /path/to/client-truststore.p12 \
  -storetype PKCS12 -storepass clientpass -noprompt
```

### Java Client Configuration:

```java
// Load truststore with CA certificate
System.setProperty("javax.net.ssl.trustStore", "/path/to/client-truststore.p12");
System.setProperty("javax.net.ssl.trustStorePassword", "clientpass");

HttpClient client = HttpClient.newBuilder()
    .sslContext(SSLContext.getDefault())
    .build();

HttpRequest request = HttpRequest.newBuilder()
    .uri(URI.create("https://server-hostname:8443/api/documents/1?publicKey=xyz"))
    .GET()
    .build();

HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
```

---

## Part 7: Security Hardening Checklist

### Certificate Management:
- [ ] CA private key stored securely with password
- [ ] Server certificates valid for 1 year max (renew regularly)
- [ ] Certificate revocation process documented
- [ ] Backup of CA key in encrypted offline storage

### Configuration:
- [ ] All passwords in environment variables (not in properties files)
- [ ] TLSv1.3 enforced (or TLSv1.2 minimum)
- [ ] Weak ciphers disabled
- [ ] Certificate validation enabled (no NonValidatingFactory)
- [ ] pg_hba.conf requires SSL for all connections

### Access Control:
- [ ] File permissions: 600 for private keys, 644 for certificates
- [ ] Database user with limited privileges (not postgres superuser)
- [ ] Firewall rules limiting access to ports 8443 and 5432
- [ ] Network segmentation (database on separate subnet if possible)

### Monitoring:
- [ ] Certificate expiration monitoring (alert 30 days before)
- [ ] SSL/TLS connection logging enabled
- [ ] Failed authentication attempts logged
- [ ] Regular security audits scheduled

### Deployment:
- [ ] .env file in .gitignore
- [ ] Secrets managed via vault/secrets manager
- [ ] Automated certificate renewal process
- [ ] Disaster recovery plan documented

---

## Part 8: Certificate Renewal Process

Certificates should be renewed annually:

```bash
# 1. Generate new server key and CSR
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs
openssl genrsa -out server-key-new.pem 2048
openssl req -new -key server-key-new.pem -out server-new.csr \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=chainofproduct-server"

# 2. Sign with CA
openssl x509 -req -in server-new.csr -CA ca/ca-cert.pem -CAkey ca/ca-key.pem \
  -CAcreateserial -out server-cert-new.pem -days 365 -sha256

# 3. Create new keystore
openssl pkcs12 -export -in server-cert-new.pem -inkey server-key-new.pem \
  -out server-keystore-new.p12 -name tomcat -CAfile ca/ca-cert.pem -caname root

# 4. Test new keystore
# Update application.properties to point to server-keystore-new.p12
# Test the application

# 5. Replace old certificates
mv server-keystore.p12 server-keystore-old.p12
mv server-keystore-new.p12 server-keystore.p12
mv server-key.pem server-key-old.pem
mv server-key-new.pem server-key.pem
mv server-cert.pem server-cert-old.pem
mv server-cert-new.pem server-cert.pem

# 6. Restart application
# Keep old certificates for 30 days in case of issues
```

---

## Testing Production Setup

### Test HTTPS Server:
```bash
# Should connect successfully
curl -v --cacert ca/ca-cert.pem https://localhost:8443/api/documents/accessible?publicKey=test

# Should fail (certificate validation)
curl https://localhost:8443/api/documents/accessible?publicKey=test
```

### Test PostgreSQL SSL:
```bash
# Should connect with SSL
psql "sslmode=verify-ca sslrootcert=/path/to/ca-cert.pem host=localhost dbname=chainofproduct user=postgres" -c "SHOW ssl;"

# Should fail (SSL required)
psql "sslmode=disable host=localhost dbname=chainofproduct user=postgres"
```

### Verify TLS Version:
```bash
# Check Spring Boot
openssl s_client -connect localhost:8443 -tls1_3

# Check PostgreSQL
openssl s_client -connect localhost:5432 -starttls postgres -tls1_2
```

---

## Troubleshooting Production Issues

### "Certificate verify failed" errors:
- Ensure CA certificate is in client truststore
- Check certificate chain is complete
- Verify certificate not expired: `openssl x509 -in server-cert.pem -noout -dates`

### "Connection refused" after enabling SSL:
- Check PostgreSQL logs: `sudo tail -f /var/log/postgresql/postgresql-17-main.log`
- Verify certificates readable: `sudo -u postgres openssl x509 -in /etc/postgresql/17/main/server.crt -noout -text`
- Check pg_hba.conf allows hostssl connections

### Performance issues:
- Consider using TLS session resumption
- Enable OCSP stapling for certificate validation
- Monitor CPU usage (encryption overhead)

---

## Additional Production Considerations

### High Availability:
- Load balancer with SSL termination
- Certificate synchronization across servers
- Database replication with SSL

### Compliance:
- Document encryption algorithms used
- Maintain certificate lifecycle logs
- Regular penetration testing

### Backup Strategy:
- Encrypted backups of CA key
- Certificate inventory database
- Disaster recovery procedures tested quarterly

---

## Deployment Summary (Tested and Working Configuration)

**✅ SUCCESSFULLY DEPLOYED** - The following configuration has been tested and verified working.

### System Architecture

**PostgreSQL Server:**
- PostgreSQL 17 with SSL enabled
- Listening on all interfaces (`listen_addresses = '*'`)
- Requires SSL for all TCP/IP connections
- Database: `chainofproduct`
- User: `postgres` with password `postgres`
- SSL certificates in `/etc/postgresql/17/main/`

**Spring Boot Application Server:**
- HTTPS on port 8443
- TLS 1.2/1.3 enabled
- Server keystore: `classpath:certs/server-keystore.p12`
- Keystore password: `ChainOfProductT45Server` (with environment variable fallback)
- Connects to PostgreSQL with SSL required
- Uses `NonValidatingFactory` for PostgreSQL SSL (development mode)

### File Locations

```
/home/caraboka/SIRS/T45-ChainOfProduct/
├── server/
│   ├── src/main/resources/
│   │   ├── application.properties          # Spring Boot config with HTTPS
│   │   └── certs/
│   │       ├── ca/
│   │       │   ├── ca-key.pem              # CA private key (password protected)
│   │       │   └── ca-cert.pem             # CA certificate (distribute to clients)
│   │       └── server-keystore.p12         # Spring Boot HTTPS keystore
│   └── pom.xml                             # Spring Boot 3.2.0, PostgreSQL driver
├── postgresql.conf                         # PostgreSQL SSL config (copy to /etc)
└── pg_hba.conf                            # PostgreSQL auth config (copy to /etc)

/etc/postgresql/17/main/
├── postgresql.conf                         # listen_addresses = '*', ssl = on
├── pg_hba.conf                            # hostssl required, hostnossl reject
├── server.key                             # PostgreSQL private key (600 postgres:postgres)
├── server.crt                             # PostgreSQL certificate (644 postgres:postgres)
└── root.crt                               # CA certificate (644 postgres:postgres)
```

### Verified Working Configuration

**Spring Boot `application.properties`:**
```properties
server.port=8443
server.ssl.enabled=true
server.ssl.key-store=classpath:certs/server-keystore.p12
server.ssl.key-store-password=${SSL_KEYSTORE_PASSWORD:ChainOfProductT45Server}
server.ssl.key-store-type=PKCS12
server.ssl.key-alias=tomcat

spring.datasource.url=jdbc:postgresql://localhost:5432/chainofproduct?user=postgres&password=postgres&ssl=true&sslmode=require
spring.datasource.hikari.data-source-properties.sslfactory=org.postgresql.ssl.NonValidatingFactory
spring.datasource.hikari.maximumPoolSize=30
spring.jpa.hibernate.ddl-auto=update
```

**PostgreSQL `postgresql.conf` (Critical Settings):**
```properties
listen_addresses = '*'                      # ⚠️ MUST BE UNCOMMENTED for remote connections
port = 5432
ssl = on
ssl_ca_file = '/etc/postgresql/17/main/root.crt'
ssl_cert_file = '/etc/postgresql/17/main/server.crt'
ssl_key_file = '/etc/postgresql/17/main/server.key'
ssl_ciphers = 'HIGH:MEDIUM:+3DES:!aNULL'
ssl_prefer_server_ciphers = on
ssl_min_protocol_version = 'TLSv1.2'
```

**PostgreSQL `pg_hba.conf` (Complete Configuration):**
```
# Local Unix socket (peer authentication)
local   all             postgres                                peer
local   all             all                                     peer

# Require SSL for all TCP/IP connections
hostssl all             all             127.0.0.1/32            scram-sha-256
hostssl all             all             ::1/128                 scram-sha-256
hostssl all             all             0.0.0.0/0               scram-sha-256
hostssl all             all             ::/0                    scram-sha-256

# Deny non-SSL connections
hostnossl all           all             all                     reject
```

### Deployment Steps (What Actually Worked)

**1. Copy Pre-Configured Files:**
```bash
sudo cp /home/caraboka/SIRS/T45-ChainOfProduct/postgresql.conf /etc/postgresql/17/main/postgresql.conf
sudo cp /home/caraboka/SIRS/T45-ChainOfProduct/pg_hba.conf /etc/postgresql/17/main/pg_hba.conf
```

**2. Generate Certificates (From Part 1 & Part 2):**
```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs
mkdir -p ca

# Create CA (Part 1)
openssl genrsa -aes256 -out ca/ca-key.pem 4096
openssl req -new -x509 -days 3650 -key ca/ca-key.pem -sha256 -out ca/ca-cert.pem \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=ChainOfProduct-CA"

# PostgreSQL certificates (Part 2)
sudo openssl genrsa -out /etc/postgresql/17/main/server.key 2048
sudo openssl req -new -key /etc/postgresql/17/main/server.key \
  -out /tmp/postgres.csr \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=postgres-server"
sudo openssl x509 -req -in /tmp/postgres.csr -CA ca/ca-cert.pem -CAkey ca/ca-key.pem \
  -CAcreateserial -out /tmp/server.crt -days 365 -sha256
sudo mv /tmp/server.crt /etc/postgresql/17/main/server.crt
sudo cp ca/ca-cert.pem /etc/postgresql/17/main/root.crt
sudo chmod 600 /etc/postgresql/17/main/server.key
sudo chmod 644 /etc/postgresql/17/main/server.crt /etc/postgresql/17/main/root.crt
sudo chown postgres:postgres /etc/postgresql/17/main/server.* /etc/postgresql/17/main/root.crt
sudo rm /tmp/postgres.csr

# Spring Boot keystore (Part 2)
openssl genrsa -out server-key.pem 2048
openssl req -new -key server-key.pem -out server.csr \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=chainofproduct-server"
openssl x509 -req -in server.csr -CA ca/ca-cert.pem -CAkey ca/ca-key.pem \
  -CAcreateserial -out server-cert.pem -days 365 -sha256
openssl pkcs12 -export -in server-cert.pem -inkey server-key.pem \
  -out server-keystore.p12 -name tomcat -CAfile ca/ca-cert.pem -caname root
  # Password: ChainOfProductT45Server
rm server.csr
```

**3. Create Database:**
```bash
sudo -u postgres createdb chainofproduct
```

**4. Restart PostgreSQL:**
```bash
sudo systemctl restart postgresql
sudo systemctl status postgresql
sudo -u postgres psql -c "SHOW ssl;"  # Should return: on
```

**5. Run Spring Boot Server:**
```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server
mvn clean spring-boot:run
```

### Verification Commands

```bash
# Test HTTPS endpoint
curl -k https://localhost:8443/api/documents/accessible?publicKey=test

# Verify PostgreSQL SSL is enabled
sudo -u postgres psql -c "SHOW ssl;"
# Expected output: on

# Test PostgreSQL SSL connection
psql "host=localhost port=5432 dbname=chainofproduct user=postgres password=postgres sslmode=require"
```

### Common Issues & Solutions

| Issue | Cause | Solution |
|-------|-------|----------|
| **Connection refused** | `listen_addresses` still set to `localhost` | Uncomment and set `listen_addresses = '*'` in postgresql.conf |
| **SSL handshake failure** | Missing NonValidatingFactory | Add `sslfactory=org.postgresql.ssl.NonValidatingFactory` to datasource |
| **Keystore password incorrect** | Password mismatch | Use `${SSL_KEYSTORE_PASSWORD:ChainOfProductT45Server}` in properties |
| **Database doesn't exist** | Database not created | Run `sudo -u postgres createdb chainofproduct` |
| **Permission denied on certs** | Wrong file permissions | Use `chmod 600` for .key, `chmod 644` for .crt/.pem |
| **PostgreSQL won't start** | SSL cert files missing/wrong paths | Check `/var/log/postgresql/postgresql-17-main.log` |
| **Spring Boot can't find keystore** | File not in resources | Ensure `server-keystore.p12` is in `src/main/resources/certs/` |

### Tested Commands

```bash
# Start Spring Boot server
cd /home/caraboka/SIRS/T45-ChainOfProduct/server
mvn clean spring-boot:run

# Test HTTPS endpoint
curl -k https://localhost:8443/api/documents/accessible?publicKey=test

# Verify PostgreSQL SSL
sudo -u postgres psql -c "SHOW ssl;"
# Expected output: on

# Test PostgreSQL connection with SSL
psql "host=localhost port=5432 dbname=chainofproduct user=postgres password=postgres sslmode=require"
```

---

**REMEMBER**: This is a production setup. Never commit certificates, keys, or passwords to version control!

### Security Recommendations for Production

1. **Change default passwords** in application.properties and PostgreSQL
2. **Use environment variables** for all sensitive values
3. **Rotate certificates annually** following Part 8 renewal process
4. **Create dedicated database user** (not postgres superuser)
5. **Implement firewall rules** to restrict port access (8443, 5432)
6. **Enable PostgreSQL logging** for security auditing
7. **Backup CA private key** to secure offline storage
8. **Monitor certificate expiration** (set alerts 30 days before)
9. **Use client certificates** for mutual TLS (set `server.ssl.client-auth=need`)
10. **Implement rate limiting** and DDoS protection at network level
