#!/bin/bash

# Script to generate client certificates for mutual TLS
# Usage: ./generate-client-cert.sh <client-name>

set -e

if [ -z "$1" ]; then
    echo "Usage: $0 <client-name>"
    echo "Example: $0 client1"
    exit 1
fi

CLIENT_NAME=$1
CERTS_DIR="./src/main/resources/certs"
CA_CERT="${CERTS_DIR}/ca/ca-cert.pem"
CA_KEY="${CERTS_DIR}/ca/ca-key.pem"

# Check if CA exists
if [ ! -f "$CA_CERT" ] || [ ! -f "$CA_KEY" ]; then
    echo "Error: CA certificate or key not found!"
    echo "Expected locations:"
    echo "  - $CA_CERT"
    echo "  - $CA_KEY"
    echo ""
    echo "Please run the CA setup from PRODUCTION_SSL_SETUP.md first."
    exit 1
fi

echo "Generating client certificate for: $CLIENT_NAME"
echo "================================================"

cd "$CERTS_DIR"

# 1. Generate client private key
echo "1. Generating private key..."
openssl genrsa -out "${CLIENT_NAME}-key.pem" 2048

# 2. Create certificate signing request (CSR)
echo "2. Creating certificate signing request..."
openssl req -new -key "${CLIENT_NAME}-key.pem" -out "${CLIENT_NAME}.csr" \
  -subj "/C=PT/ST=Lisbon/L=Lisbon/O=Tecnico/OU=SIRS/CN=${CLIENT_NAME}"

# 3. Sign with CA
echo "3. Signing certificate with CA..."
echo "   (You will be prompted for CA password)"
openssl x509 -req -in "${CLIENT_NAME}.csr" \
  -CA ca/ca-cert.pem \
  -CAkey ca/ca-key.pem \
  -CAcreateserial \
  -out "${CLIENT_NAME}-cert.pem" \
  -days 365 -sha256

# 4. Create PKCS12 keystore for client
echo "4. Creating PKCS12 keystore..."
openssl pkcs12 -export \
  -in "${CLIENT_NAME}-cert.pem" \
  -inkey "${CLIENT_NAME}-key.pem" \
  -out "${CLIENT_NAME}-keystore.p12" \
  -name "${CLIENT_NAME}" \
  -CAfile ca/ca-cert.pem \
  -caname root \
  -passout pass:clientpass123

# 5. Create bundle with cert + key + CA
echo "5. Creating certificate bundle..."
cat "${CLIENT_NAME}-cert.pem" "${CLIENT_NAME}-key.pem" ca/ca-cert.pem > "${CLIENT_NAME}-bundle.pem"

# 6. Clean up CSR
rm "${CLIENT_NAME}.csr"

echo ""
echo "✅ Client certificate generated successfully!"
echo ""
echo "Files created:"
echo "  - ${CLIENT_NAME}-key.pem          (Private key - keep secure!)"
echo "  - ${CLIENT_NAME}-cert.pem         (Certificate)"
echo "  - ${CLIENT_NAME}-keystore.p12     (PKCS12 keystore, password: clientpass123)"
echo "  - ${CLIENT_NAME}-bundle.pem       (All-in-one bundle)"
echo ""
echo "To distribute to client:"
echo "  - ${CLIENT_NAME}-keystore.p12 + ca/ca-cert.pem"
echo "  OR"
echo "  - ${CLIENT_NAME}-bundle.pem"
echo ""
echo "Test with curl:"
echo "  curl --cert ${CLIENT_NAME}-cert.pem \\"
echo "       --key ${CLIENT_NAME}-key.pem \\"
echo "       --cacert ca/ca-cert.pem \\"
echo "       https://localhost:8443/api/documents/accessible?publicKey=test"
echo ""
