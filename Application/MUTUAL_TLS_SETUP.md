# Mutual TLS (mTLS) Setup Guide

## Overview

Mutual TLS provides two-way authentication where both the client and server verify each other's identity using X.509 certificates. This is more secure than regular TLS where only the server is authenticated.

---

## Part 1: Server-Side Configuration

### Step 1: Create Truststore for Client Certificates

The truststore contains the CA certificate that will verify client certificates.

```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs

# Import your CA certificate into a truststore
keytool -importcert -alias chainofproduct-ca \
  -file ca/ca-cert.pem \
  -keystore truststore.p12 \
  -storetype PKCS12 \
  -storepass ${SSL_TRUSTSTORE_PASSWORD:-ChainOfProductT45Trust} \
  -noprompt
```

**Alternative using OpenSSL:**
```bash
# Convert CA cert to PKCS12 format
openssl pkcs12 -export -nokeys \
  -in ca/ca-cert.pem \
  -out truststore.p12 \
  -name chainofproduct-ca \
  -passout pass:${SSL_TRUSTSTORE_PASSWORD:-ChainOfProductT45Trust}
```

### Step 2: Update Environment Variables

Add to your `.env` file:

```bash
# Server keystore (already exists)
SSL_KEYSTORE_PASSWORD=ChainOfProductT45Server

# Truststore for client certificates (new)
SSL_TRUSTSTORE_PASSWORD=ChainOfProductT45Trust
```

### Step 3: Verify Server Configuration

Your `application.properties` should now have:

```properties
server.ssl.enabled=true
server.ssl.key-store=classpath:certs/server-keystore.p12
server.ssl.key-store-password=${SSL_KEYSTORE_PASSWORD}
server.ssl.key-store-type=PKCS12
server.ssl.key-alias=tomcat

# Mutual TLS - Require client certificates
server.ssl.client-auth=need
server.ssl.trust-store=classpath:certs/truststore.p12
server.ssl.trust-store-password=${SSL_TRUSTSTORE_PASSWORD}
server.ssl.trust-store-type=PKCS12
```

**Options for `server.ssl.client-auth`:**
- `none` - No client authentication (regular TLS)
- `want` - Request client certificate but allow connection without it
- `need` - Require client certificate (strict mTLS)

---

## Part 2: Generate Client Certificates

Each client needs a certificate signed by your CA.

### Generate Client Certificate (for each client):

```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs

# Set client identifier
CLIENT_NAME="client1"  # Change for each client

# 1. Generate client private key
openssl genrsa -out ${CLIENT_NAME}-key.pem 2048

# 2. Create certificate signing request (CSR)
openssl req -new -key ${CLIENT_NAME}-key.pem -out ${CLIENT_NAME}.csr \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=${CLIENT_NAME}"

# 3. Sign with your CA
openssl x509 -req -in ${CLIENT_NAME}.csr \
  -CA ca/ca-cert.pem \
  -CAkey ca/ca-key.pem \
  -CAcreateserial \
  -out ${CLIENT_NAME}-cert.pem \
  -days 365 -sha256
# Enter CA password when prompted

# 4. Create PKCS12 keystore for client
openssl pkcs12 -export \
  -in ${CLIENT_NAME}-cert.pem \
  -inkey ${CLIENT_NAME}-key.pem \
  -out ${CLIENT_NAME}-keystore.p12 \
  -name ${CLIENT_NAME} \
  -CAfile ca/ca-cert.pem \
  -caname root \
  -passout pass:clientpass123

# 5. Clean up CSR
rm ${CLIENT_NAME}.csr

# 6. Create a bundle with cert + key + CA for easy distribution
cat ${CLIENT_NAME}-cert.pem ${CLIENT_NAME}-key.pem ca/ca-cert.pem > ${CLIENT_NAME}-bundle.pem
```

### Files to distribute to the client:
- `client1-keystore.p12` - Client certificate and private key
- `ca/ca-cert.pem` - CA certificate to verify server
- Or use `client1-bundle.pem` for all-in-one

---

## Part 3: Client Configuration

### Java Client Example

```java
import javax.net.ssl.*;
import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyStore;

public class MutualTLSClient {
    
    public static void main(String[] args) throws Exception {
        // Load client keystore (contains client cert + private key)
        KeyStore clientKeyStore = KeyStore.getInstance("PKCS12");
        try (FileInputStream fis = new FileInputStream("certs/client1-keystore.p12")) {
            clientKeyStore.load(fis, "clientpass123".toCharArray());
        }
        
        // Load truststore (contains CA cert to verify server)
        // Use the truststore created with keytool
        KeyStore trustStore = KeyStore.getInstance("PKCS12");
        try (FileInputStream fis = new FileInputStream("certs/client-truststore.p12")) {
            trustStore.load(fis, "clientpass".toCharArray());
        }
        
        // Create KeyManager with client certificate
        KeyManagerFactory keyManagerFactory = KeyManagerFactory.getInstance("SunX509");
        keyManagerFactory.init(clientKeyStore, "clientpass123".toCharArray());
        
        // Create TrustManager with CA certificate
        TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance("SunX509");
        trustManagerFactory.init(trustStore);
        
        // Create SSL context
        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(
            keyManagerFactory.getKeyManagers(),
            trustManagerFactory.getTrustManagers(),
            null
        );
        
        // Create HTTP client with mutual TLS
        HttpClient client = HttpClient.newBuilder()
            .sslContext(sslContext)
            .build();
        
        // Make request
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("https://localhost:8443/api/documents/accessible?publicKey=test"))
            .GET()
            .build();
        
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println("Response: " + response.body());
    }
}
```

### cURL Client Example

```bash
# Using PEM files
curl --cert client1-cert.pem \
     --key client1-key.pem \
     --cacert ca/ca-cert.pem \
     https://localhost:8443/api/documents/accessible?publicKey=test

# Using PKCS12 keystore
curl --cert-type P12 \
     --cert client1-keystore.p12:clientpass123 \
     --cacert ca/ca-cert.pem \
     https://localhost:8443/api/documents/accessible?publicKey=test
```

### Python Client Example

```python
import requests

response = requests.get(
    'https://localhost:8443/api/documents/accessible?publicKey=test',
    cert=('client1-cert.pem', 'client1-key.pem'),  # Client certificate
    verify='ca/ca-cert.pem'  # CA cert to verify server
)
print(response.text)
```

### Browser Configuration

1. Import `client1-keystore.p12` into browser:
   - **Chrome/Edge**: Settings → Privacy & Security → Security → Manage Certificates → Your Certificates → Import
   - **Firefox**: Settings → Privacy & Security → View Certificates → Your Certificates → Import

2. Import `ca/ca-cert.pem` as trusted CA:
   - **Chrome/Edge**: Settings → Privacy & Security → Security → Manage Certificates → Trusted Root → Import
   - **Firefox**: Settings → Privacy & Security → View Certificates → Authorities → Import

3. Browse to `https://localhost:8443` - browser will prompt to select client certificate

---

## Part 4: Extract Client Identity in Spring Boot

With mTLS, you can access client certificate details in your controllers:

```java
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.HttpServletRequest;
import java.security.cert.X509Certificate;

@RestController
@RequestMapping("/api")
public class SecureController {
    
    @GetMapping("/client-info")
    public String getClientInfo(HttpServletRequest request) {
        X509Certificate[] certs = (X509Certificate[]) request.getAttribute("javax.servlet.request.X509Certificate");
        
        if (certs != null && certs.length > 0) {
            X509Certificate clientCert = certs[0];
            String clientDN = clientCert.getSubjectX500Principal().getName();
            String clientCN = extractCN(clientDN);
            
            return "Authenticated client: " + clientCN;
        }
        
        return "No client certificate";
    }
    
    private String extractCN(String dn) {
        // Extract CN from DN (e.g., "CN=client1,OU=SIRS,O=Tecnico,L=Lisbon,ST=Lisbon,C=PT")
        String[] parts = dn.split(",");
        for (String part : parts) {
            if (part.trim().startsWith("CN=")) {
                return part.trim().substring(3);
            }
        }
        return dn;
    }
}
```

---

## Part 5: Security Filter for Authorization

Create a filter to extract and validate client certificates:

```java
package pt.tecnico.ChainOfProduct.security;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.cert.X509Certificate;

@Component
public class ClientCertificateFilter implements Filter {
    
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        X509Certificate[] certs = (X509Certificate[]) httpRequest.getAttribute("javax.servlet.request.X509Certificate");
        
        if (certs != null && certs.length > 0) {
            X509Certificate clientCert = certs[0];
            String clientCN = extractCN(clientCert.getSubjectX500Principal().getName());
            
            // Store client identity in request attribute for use in controllers
            httpRequest.setAttribute("clientIdentity", clientCN);
            
            // Optional: Extract public key
            String publicKey = java.util.Base64.getEncoder().encodeToString(
                clientCert.getPublicKey().getEncoded()
            );
            httpRequest.setAttribute("clientPublicKey", publicKey);
        }
        
        chain.doFilter(request, response);
    }
    
    private String extractCN(String dn) {
        String[] parts = dn.split(",");
        for (String part : parts) {
            if (part.trim().startsWith("CN=")) {
                return part.trim().substring(3);
            }
        }
        return dn;
    }
}
```

---

## Part 6: Testing Mutual TLS

### Start the Server

```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server
source .env
mvn clean spring-boot:run
```

### Test with Valid Client Certificate

```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs

# Should succeed with HTTP 200
curl --cert client1-cert.pem \
     --key client1-key.pem \
     --cacert ca/ca-cert.pem \
     -v https://localhost:8443/api/documents/accessible?publicKey=test
```

### Test without Client Certificate

```bash
# Should fail with SSL handshake error
curl --cacert ca/ca-cert.pem \
     -v https://localhost:8443/api/documents/accessible?publicKey=test

# Expected error: "SSL peer handshake failed" or "certificate required"
```

### Test with Invalid Client Certificate

```bash
# Generate a self-signed cert not from your CA
openssl req -x509 -newkey rsa:2048 -keyout bad-key.pem -out bad-cert.pem -days 365 -nodes \
  -subj "/CN=BadClient"

# Should fail - certificate not signed by trusted CA
curl --cert bad-cert.pem \
     --key bad-key.pem \
     --cacert ca/ca-cert.pem \
     -v https://localhost:8443/api/documents/accessible?publicKey=test
```

---

## Part 7: Certificate Revocation (Advanced)

To revoke a client certificate:

### Create Certificate Revocation List (CRL):

```bash
cd /home/caraboka/SIRS/T45-ChainOfProduct/server/src/main/resources/certs

# Create CRL
openssl ca -gencrl -keyfile ca/ca-key.pem -cert ca/ca-cert.pem -out ca/ca-crl.pem
# Enter CA password

# Revoke a certificate
openssl ca -revoke client1-cert.pem -keyfile ca/ca-key.pem -cert ca/ca-cert.pem
# Enter CA password

# Regenerate CRL
openssl ca -gencrl -keyfile ca/ca-key.pem -cert ca/ca-cert.pem -out ca/ca-crl.pem
```

### Configure Spring Boot to use CRL:

Add to `application.properties`:
```properties
server.ssl.crl=classpath:certs/ca/ca-crl.pem
```

---

## Part 8: Production Considerations

### Security Best Practices:

1. **Certificate Validity**: Client certificates valid for 1 year maximum
2. **Certificate Storage**: Store client keystores securely (password-protected)
3. **Private Key Protection**: Never transmit private keys over insecure channels
4. **Revocation**: Implement CRL or OCSP for certificate revocation
5. **Monitoring**: Log all client certificate authentications
6. **Rotation**: Regular certificate rotation policy

### Performance:

- **Connection Pooling**: TLS handshake is expensive, reuse connections
- **Session Resumption**: Enable TLS session tickets for faster reconnection
- **Hardware Acceleration**: Use hardware SSL acceleration if available

### Certificate Distribution:

- **Secure Channel**: Use out-of-band secure channel to distribute client certificates
- **One Certificate Per Client**: Don't share certificates between clients
- **Expiration Alerts**: Notify clients before certificate expiration
- **Automated Renewal**: Implement automated certificate renewal process

---

## Troubleshooting

### "Received fatal alert: bad_certificate"
- Client certificate not signed by trusted CA
- Check truststore contains correct CA certificate
- Verify client certificate chain is complete

### "Received fatal alert: certificate_required"
- Server requires client certificate (`client-auth=need`)
- Client not providing certificate
- Check client configuration includes cert and key

### "PKCS12 KeyStore not available"
- Ensure Java has unlimited strength crypto policy
- Check keystore file exists and is readable
- Verify password is correct

### "Certificate has expired"
- Regenerate expired certificates
- Check system clock is correct
- Verify certificate validity dates: `openssl x509 -in cert.pem -noout -dates`

---

## Quick Reference

### Server Files:
- `server-keystore.p12` - Server certificate and private key
- `truststore.p12` - CA certificate to verify clients
- `ca/ca-cert.pem` - CA public certificate
- `ca/ca-key.pem` - CA private key (keep secure!)

### Client Files (per client):
- `client1-keystore.p12` - Client certificate and private key
- `ca/ca-cert.pem` - CA certificate to verify server

### Environment Variables:
```bash
SSL_KEYSTORE_PASSWORD=ChainOfProductT45Server
SSL_TRUSTSTORE_PASSWORD=ChainOfProductT45Trust
```

### Application Properties:
```properties
server.ssl.client-auth=need              # Require client certificates
server.ssl.trust-store=classpath:certs/truststore.p12
server.ssl.trust-store-password=${SSL_TRUSTSTORE_PASSWORD}
```

---

## Summary

**Mutual TLS Setup Steps:**

1. ✅ Create truststore with CA certificate
2. ✅ Configure `application.properties` with `client-auth=need`
3. ✅ Generate client certificates signed by CA
4. ✅ Distribute client certificates securely
5. ✅ Configure clients to use certificates
6. ✅ Implement certificate-based authorization in application
7. ✅ Test with valid and invalid certificates
8. ✅ Monitor and maintain certificates

**Benefits of Mutual TLS:**
- Strong authentication (cryptographic proof of identity)
- Protection against impersonation attacks
- No password transmission
- Perfect for machine-to-machine communication
- Compliance with security standards (PCI-DSS, HIPAA, etc.)
