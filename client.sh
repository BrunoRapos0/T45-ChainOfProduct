#!/bin/bash

set -e

CN="Application"
NAME="application"
PASSWORD="changeme"

echo "=============================="
echo " Client Setup Script"
echo "=============================="

echo "[1] Creating user CSR..."
openssl req -new \
  -key ./src/main/resources/keys/$NAME.key \
  -out ./src/main/resources/certs/$NAME.csr \
  -subj "/CN=$CN"

echo "[2] Signing user certificate with CA..."
openssl x509 -req \
  -days 365 \
  -in ./src/main/resources/certs/$NAME.csr \
  -CA ./src/main/resources/certs/ca.crt \
  -CAkey ./src/main/resources/keys/ca.key \
  -out ./src/main/resources/certs/$NAME.crt

echo "[3] Converting user certificate to PEM..."
openssl x509 -in ./src/main/resources/certs/$NAME.crt -out ./src/main/resources/certs/$NAME.pem

echo "[4] Creating user PKCS#12 file..."
openssl pkcs12 -export \
  -in ./src/main/resources/certs/$NAME.crt \
  -inkey ./src/main/resources/keys/$NAME.key \
  -certfile ./src/main/resources/certs/ca.crt \
  -out ./src/main/resources/certs/$NAME.p12 \
  -password pass:$PASSWORD

echo "[5] Importing CA certificate into user truststore..."
keytool -import -trustcacerts \
  -file ./src/main/resources/certs/ca.pem \
  -alias servercert \
  -keystore ./src/main/resources/certs/${NAME}_truststore.jks \
  -storepass $PASSWORD \
  -keypass $PASSWORD \
  -noprompt

echo "=================================="
echo " Client setup completed!"
echo "=================================="
echo

