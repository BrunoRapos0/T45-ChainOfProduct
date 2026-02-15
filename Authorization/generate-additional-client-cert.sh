#!/bin/bash

# Script to generate additional client certificates for Group Server
# Usage: ./generate-additional-client-cert.sh <client-name>
#
# This is useful if you need to create certificates for other clients
# that need to access the Group Server (beyond the Transaction Server)

set -e

if [ -z "$1" ]; then
    echo "Usage: $0 <client-name>"
    echo "Example: $0 admin-client"
    exit 1
fi

CLIENT_NAME=$1
CERTS_DIR="./src/main/resources/certs"
CA_CERT="${CERTS_DIR}/ca/ca-cert.pem"
CA_KEY="${CERTS_DIR}/ca/ca-key.pem"
CA_PASS="GroupServerCAPass123"

# Check if CA exists
if [ ! -f "$CA_CERT" ] || [ ! -f "$CA_KEY" ]; then
    echo "Error: CA certificate or key not found!"
    echo "Expected locations:"
    echo "  - $CA_CERT"
    echo "  - $CA_KEY"
    echo ""
    echo "Please run ./setup-group-server-tls.sh first."
    exit 1
fi

echo "Generating client certificate for: $CLIENT_NAME"
echo "================================================"

cd "$CERTS_DIR/clients"

# 1. Generate client private key
echo "1. Generating private key..."
openssl genrsa -out "${CLIENT_NAME}-key.pem" 2048

# 2. Create certificate signing request (CSR)
echo "2. Creating certificate signing request..."
openssl req -new -key "${CLIENT_NAME}-key.pem" -out "${CLIENT_NAME}.csr" \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=ChainOfProduct/OU=GroupServerClient/CN=${CLIENT_NAME}"

# 3. Sign with CA
echo "3. Signing certificate with CA..."
openssl x509 -req -in "${CLIENT_NAME}.csr" \
  -CA ../ca/ca-cert.pem \
  -CAkey ../ca/ca-key.pem \
  -CAcreateserial \
  -out "${CLIENT_NAME}-cert.pem" \
  -days 365 -sha256 \
  -passin pass:${CA_PASS}

# 4. Create PKCS12 keystore for client
echo "4. Creating PKCS12 keystore..."
openssl pkcs12 -export \
  -in "${CLIENT_NAME}-cert.pem" \
  -inkey "${CLIENT_NAME}-key.pem" \
  -out "${CLIENT_NAME}-keystore.p12" \
  -name "${CLIENT_NAME}" \
  -CAfile ../ca/ca-cert.pem \
  -caname root \
  -passout pass:clientpass123

# 5. Create bundle with cert + key + CA
echo "5. Creating certificate bundle..."
cat "${CLIENT_NAME}-cert.pem" "${CLIENT_NAME}-key.pem" ../ca/ca-cert.pem > "${CLIENT_NAME}-bundle.pem"

# 6. Clean up CSR
rm "${CLIENT_NAME}.csr"

echo ""
echo "✅ Client certificate generated successfully!"
echo ""
echo "Files created in src/main/resources/certs/clients/:"
echo "  - ${CLIENT_NAME}-key.pem          (Private key - keep secure!)"
echo "  - ${CLIENT_NAME}-cert.pem         (Certificate)"
echo "  - ${CLIENT_NAME}-keystore.p12     (PKCS12 keystore, password: clientpass123)"
echo "  - ${CLIENT_NAME}-bundle.pem       (All-in-one bundle)"
echo ""
echo "Test with curl:"
echo "  cd src/main/resources/certs"
echo "  curl --cert clients/${CLIENT_NAME}-cert.pem \\"
echo "       --key clients/${CLIENT_NAME}-key.pem \\"
echo "       --cacert ca/ca-cert.pem \\"
echo "       https://localhost:8445/internal/groups"
echo ""
