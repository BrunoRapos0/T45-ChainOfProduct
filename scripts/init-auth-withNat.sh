#!/bin/bash

# Update and Install needed packages
sudo apt update

sudo apt install iptables-persistent

sudo apt install openjdk-21-jdk -y

sudo apt install maven

# Set environmental variables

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

# Compile the application and run it for the first time
cd ./Authorization

mvn clean compile

# Start Spring Boot in background
mvn spring-boot:run &
APP_PID=$!

# Wait until the app is up (adjust time if needed)
sleep 20

# Stop Spring Boot
echo "Stopping Spring Boot..."
kill $APP_PID

# Update /etc/network/interfaces
sudo bash -c 'cat <<EOL > /etc/network/interfaces
source /etc/network/interfaces.d/*

# The loopback network interface
auto lo eth0
iface lo inet loopback

# sw-1 interface
iface eth0 inet static
        address 192.168.0.20
        netmask 255.255.255.0
'

# Restart the network service
sudo /etc/init.d/networking restart
