#!/bin/bash

# Set environmental variables just to be sure
sudo bash -c 'cat <<EOL > ./Authorization/.env
# Environment variables for Authorization Server

# Database Configuration
DB_URL=jdbc:postgresql://localhost:5432/chainofproductgroup
DB_USERNAME=postgres
DB_PASSWORD=changeit

# SSL/TLS Configuration
SSL_KEYSTORE_PASSWORD=changeme
SSL_TRUSTSTORE_PASSWORD=changeme
'

# Restart the network service
sudo /etc/init.d/networking restart

# Run the authorization service
cd ./Authorization

mvn spring-boot:run
