# SSL/TLS Configuration Guide

## Server HTTPS Configuration

The Spring Boot server is now configured to run on HTTPS (port 8443) with TLS encryption.

### Server Certificates
- **Keystore**: `src/main/resources/certs/server-keystore.p12`
- **Password**: `changeit`
- **Alias**: `tomcat`

### Client Access
Clients should connect to: `https://localhost:8443`

Example Java client code:
```java
HttpClient client = HttpClient.newBuilder()
    .sslContext(SSLContext.getDefault())
    .build();

HttpRequest request = HttpRequest.newBuilder()
    .uri(URI.create("https://localhost:8443/api/documents/1?publicKey=xyz"))
    .GET()
    .build();

HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
```

---

## PostgreSQL SSL Configuration

### Step 1: Enable SSL in PostgreSQL

Edit PostgreSQL configuration file (`postgresql.conf`):
```bash
sudo nano /etc/postgresql/13/main/postgresql.conf
```

Add/modify these lines:
```properties
ssl = on
ssl_cert_file = '/etc/postgresql/13/main/server.crt'
ssl_key_file = '/etc/postgresql/13/main/server.key'
ssl_ca_file = '/etc/postgresql/13/main/root.crt'
```

### Step 2: Generate PostgreSQL Server Certificates

```bash
# Navigate to PostgreSQL config directory
cd /etc/postgresql/13/main/

# Generate private key
sudo openssl genrsa -out server.key 2048

# Generate certificate
sudo openssl req -new -x509 -key server.key -out server.crt -days 3650 \
  -subj "/CN=localhost/OU=SIRS/O=Tecnico/L=Lisbon/ST=Lisbon/C=PT"

# Copy certificate as CA (for self-signed)
sudo cp server.crt root.crt

# Set proper permissions
sudo chmod 600 server.key
sudo chown postgres:postgres server.key server.crt root.crt
```

### Step 3: Configure pg_hba.conf

Edit `pg_hba.conf`:
```bash
sudo nano /etc/postgresql/13/main/pg_hba.conf
```

Change the local connection to require SSL:
```
# TYPE  DATABASE        USER            ADDRESS                 METHOD
hostssl all             all             127.0.0.1/32            md5
hostssl all             all             ::1/128                 md5
```

### Step 4: Restart PostgreSQL

```bash
sudo systemctl restart postgresql
```

### Step 5: Test SSL Connection

```bash
psql "sslmode=require host=localhost dbname=chainofproduct user=postgres"
```

---

## Verification

### Test HTTPS Server
```bash
curl -k https://localhost:8443/api/documents/accessible?publicKey=test
```

### Test PostgreSQL SSL
```bash
psql "sslmode=require host=localhost dbname=chainofproduct user=postgres" -c "SHOW ssl;"
```

Should return: `ssl | on`

---

## Security Notes

⚠️ **Important**: The current setup uses self-signed certificates for development.

For production:
1. Use certificates from a trusted Certificate Authority (CA)
2. Change default passwords in `application.properties`
3. Store keystore passwords in environment variables or secure vaults
4. Enable mutual TLS (mTLS) for client authentication
5. Use proper certificate validation (remove `NonValidatingFactory`)

---

## Troubleshooting

### PostgreSQL Connection Issues
If you see SSL errors, check:
```bash
# Check PostgreSQL logs
sudo tail -f /var/log/postgresql/postgresql-13-main.log

# Verify SSL is enabled
sudo -u postgres psql -c "SHOW ssl;"
```

### HTTPS Certificate Issues
If clients can't connect, they may need to trust the self-signed certificate:
```bash
# Export server certificate
keytool -exportcert -alias tomcat -keystore src/main/resources/certs/server-keystore.p12 \
  -storepass changeit -file server-cert.crt

# Import to Java cacerts
sudo keytool -importcert -alias spring-server -file server-cert.crt \
  -keystore $JAVA_HOME/lib/security/cacerts -storepass changeit
```

---

## Development Mode

To temporarily disable SSL for testing:

In `application.properties`:
```properties
server.ssl.enabled=false
server.port=8080
spring.datasource.url=jdbc:postgresql://localhost:5432/chainofproduct?user=postgres&password=postgres
```
