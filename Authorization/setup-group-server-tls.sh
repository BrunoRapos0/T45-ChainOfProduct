#!/bin/bash

# Group Server TLS Setup Script
# This script generates all certificates needed for mutual TLS on Group Server
# 
# USAGE: ./setup-group-server-tls.sh
#
# This will create:
# 1. CA (Certificate Authority) for Group Server
# 2. Group Server certificate (for HTTPS)
# 3. Truststore for Transaction Server client certificate
# 4. Transaction Server client certificate to communicate with Group Server

set -e

echo "=================================================="
echo "  Group Server Mutual TLS Setup"
echo "=================================================="
echo ""

# Configuration
CERTS_DIR="./src/main/resources/certs"
CA_DIR="${CERTS_DIR}/ca"
KEYSTORE_PASS="GroupServerKeyPass123"
TRUSTSTORE_PASS="GroupServerTrustPass123"
CA_PASS="GroupServerCAPass123"

# Create directories
echo "Creating certificate directories..."
mkdir -p "${CA_DIR}"
mkdir -p "${CERTS_DIR}/clients"

cd "${CERTS_DIR}"

# ===========================
# PART 1: Create CA
# ===========================
echo ""
echo "PART 1: Creating Certificate Authority (CA)..."
echo "----------------------------------------------"

if [ -f "${CA_DIR}/ca-key.pem" ]; then
    echo "⚠️  CA already exists. Skipping CA creation."
    echo "   Delete ${CA_DIR}/ca-key.pem to regenerate."
else
    # Generate CA private key
    echo "1. Generating CA private key..."
    openssl genrsa -aes256 -out ca/ca-key.pem -passout pass:${CA_PASS} 4096

    # Generate CA certificate
    echo "2. Generating CA certificate..."
    openssl req -new -x509 -days 3650 -key ca/ca-key.pem -sha256 \
      -out ca/ca-cert.pem \
      -passin pass:${CA_PASS} \
      -subj "/C=PT/ST=Lisbon/L=Lisbon/O=ChainOfProduct/OU=GroupServer/CN=GroupServer-CA"

    echo "✅ CA created successfully!"
fi

# ===========================
# PART 2: Create Group Server Certificate
# ===========================
echo ""
echo "PART 2: Creating Group Server Certificate..."
echo "----------------------------------------------"

# Generate server private key
echo "1. Generating server private key..."
openssl genrsa -out groupserver-key.pem 2048

# Create server certificate signing request
echo "2. Creating server CSR..."
openssl req -new -key groupserver-key.pem -out groupserver.csr \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=ChainOfProduct/OU=GroupServer/CN=localhost"

# Sign server certificate with CA
echo "3. Signing server certificate with CA..."
openssl x509 -req -in groupserver.csr \
  -CA ca/ca-cert.pem \
  -CAkey ca/ca-key.pem \
  -CAcreateserial \
  -out groupserver-cert.pem \
  -days 365 -sha256 \
  -passin pass:${CA_PASS}

# Create PKCS12 keystore for server
echo "4. Creating server keystore (PKCS12)..."
openssl pkcs12 -export \
  -in groupserver-cert.pem \
  -inkey groupserver-key.pem \
  -out groupserver.p12 \
  -name groupserver \
  -CAfile ca/ca-cert.pem \
  -caname root \
  -passout pass:${KEYSTORE_PASS}

# Clean up CSR
rm groupserver.csr

echo "✅ Group Server certificate created!"

# ===========================
# PART 3: Create Truststore for Client Certificates
# ===========================
echo ""
echo "PART 3: Creating Truststore for Client Authentication..."
echo "---------------------------------------------------------"

# Import CA certificate into truststore (to verify client certificates)
echo "1. Creating truststore with CA certificate..."
keytool -importcert -noprompt \
  -alias groupserver-ca \
  -file ca/ca-cert.pem \
  -keystore groupserver_truststore.jks \
  -storepass ${TRUSTSTORE_PASS} \
  -storetype JKS

echo "✅ Truststore created!"

# ===========================
# PART 4: Create Transaction Server Client Certificate
# ===========================
echo ""
echo "PART 4: Creating Transaction Server Client Certificate..."
echo "----------------------------------------------------------"

CLIENT_NAME="transaction-server"

# Generate client private key
echo "1. Generating client private key..."
openssl genrsa -out clients/${CLIENT_NAME}-key.pem 2048

# Create client certificate signing request
echo "2. Creating client CSR..."
openssl req -new -key clients/${CLIENT_NAME}-key.pem -out clients/${CLIENT_NAME}.csr \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=ChainOfProduct/OU=TransactionServer/CN=transaction-server"

# Sign client certificate with CA
echo "3. Signing client certificate with CA..."
openssl x509 -req -in clients/${CLIENT_NAME}.csr \
  -CA ca/ca-cert.pem \
  -CAkey ca/ca-key.pem \
  -CAcreateserial \
  -out clients/${CLIENT_NAME}-cert.pem \
  -days 365 -sha256 \
  -passin pass:${CA_PASS}

# Create PKCS12 keystore for client
echo "4. Creating client keystore (PKCS12)..."
openssl pkcs12 -export \
  -in clients/${CLIENT_NAME}-cert.pem \
  -inkey clients/${CLIENT_NAME}-key.pem \
  -out clients/${CLIENT_NAME}-keystore.p12 \
  -name ${CLIENT_NAME} \
  -CAfile ca/ca-cert.pem \
  -caname root \
  -passout pass:txserverpass123

# Create bundle for easy distribution
echo "5. Creating certificate bundle..."
cat clients/${CLIENT_NAME}-cert.pem clients/${CLIENT_NAME}-key.pem ca/ca-cert.pem > clients/${CLIENT_NAME}-bundle.pem

# Clean up CSR
rm clients/${CLIENT_NAME}.csr

echo "✅ Transaction Server client certificate created!"

# ===========================
# SUMMARY
# ===========================
echo ""
echo "=================================================="
echo "  ✅ TLS Setup Complete!"
echo "=================================================="
echo ""
echo "Files created:"
echo ""
echo "CA (Certificate Authority):"
echo "  - ca/ca-cert.pem                    (Public CA certificate)"
echo "  - ca/ca-key.pem                     (CA private key - KEEP SECURE!)"
echo ""
echo "Group Server (HTTPS):"
echo "  - groupserver.p12                   (Server keystore)"
echo "  - groupserver-cert.pem              (Server certificate)"
echo "  - groupserver-key.pem               (Server private key)"
echo "  - groupserver_truststore.jks        (Truststore for client verification)"
echo ""
echo "Transaction Server Client:"
echo "  - clients/transaction-server-cert.pem       (Client certificate)"
echo "  - clients/transaction-server-key.pem        (Client private key)"
echo "  - clients/transaction-server-keystore.p12   (Client keystore)"
echo "  - clients/transaction-server-bundle.pem     (All-in-one bundle)"
echo ""
echo "Passwords (add to .env):"
echo "  SSL_KEYSTORE_PASSWORD=${KEYSTORE_PASS}"
echo "  SSL_TRUSTSTORE_PASSWORD=${TRUSTSTORE_PASS}"
echo ""
echo "Next Steps:"
echo ""
echo "1. Update Group Server .env file:"
echo "   cp .env.example .env"
echo "   # Edit with database credentials and SSL passwords"
echo ""
echo "2. Copy Transaction Server client certificate to Transaction Server:"
echo "   cp clients/transaction-server-keystore.p12 ../../server/src/main/resources/certs/"
echo "   cp ca/ca-cert.pem ../../server/src/main/resources/certs/groupserver-ca-cert.pem"
echo ""
echo "3. Update Transaction Server to use client certificate when calling Group Server"
echo "   (See GroupServerClient.java)"
echo ""
echo "4. Start Group Server:"
echo "   mvn spring-boot:run"
echo ""
echo "5. Test with curl:"
echo "   curl --cert clients/transaction-server-cert.pem \\"
echo "        --key clients/transaction-server-key.pem \\"
echo "        --cacert ca/ca-cert.pem \\"
echo "        https://localhost:8445/internal/groups"
echo ""
