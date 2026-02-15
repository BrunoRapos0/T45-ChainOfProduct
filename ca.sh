#!/bin/bash

set -e

PASSWORD="changeme"

echo "=============================="
echo " CA Setup Script"
echo "=============================="

echo "[1] Creating self-signed CA certificate..."
openssl req -x509 -new -nodes \
  -key ./src/main/resources/keys/ca.key \
  -sha256 \
  -days 3650 \
  -out ./src/main/resources/certs/ca.crt \
  -subj "/CN=CA" \
  -extensions v3_ca \
  -config /etc/ssl/openssl.cnf

echo "[2] Creating CA serial file..."
echo 01 > ./src/main/resources/certs/ca.srl

echo "[3] Converting server certificate to PEM..."
openssl x509 -in ./src/main/resources/certs/ca.crt -out ./src/main/resources/certs/ca.pem

echo "[4] Creating server PKCS#12 file..."
openssl pkcs12 -export \
  -in ./src/main/resources/certs/ca.crt \
  -inkey ./src/main/resources/keys/ca.key \
  -out ./src/main/resources/certs/ca.p12 \
  -password pass:$PASSWORD

echo "=================================="
echo " CA setup completed!"
echo "=================================="
echo
