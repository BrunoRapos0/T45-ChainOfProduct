#!/bin/bash

# Set environmental variables just to be sure
sudo bash -c 'cat <<EOL > ./Application/.env
# Spring Boot SSL Configuration
SSL_KEYSTORE_PASSWORD=changeme
SSL_TRUSTSTORE_PASSWORD=changeme

# Database Credentials
DB_USERNAME=postgres
DB_PASSWORD=changeit
DB_URL=jdbc:postgresql://192.168.0.10:5432/chainofproduct?ssl=true&sslmode=require

# Authorization Server
AUTHSERVER_URL=https://192.168.0.20:8445

# Optional: CA Password (if needed for operations)
CA_PASSWORD=changeme
'

# Restart the network service
sudo /etc/init.d/networking restart

# Run the application
cd ./Application

mvn spring-boot:run
