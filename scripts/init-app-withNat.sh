#!/bin/bash

# Update and Install needed packages
sudo apt update

sudo apt install iptables-persistent

sudo apt install openjdk-21-jdk -y

sudo apt install maven

# Set environmental variables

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

# Compile the application and run it for the first time
cd ./Application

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
auto lo eth0 eth1 eth2 eth3
iface lo inet loopback

# sw-1 interface
iface eth0 inet static
        address 192.168.0.100
        netmask 255.255.255.0

# sw-2 interface
iface eth1 inet static
        address 192.168.1.101
        netmask 255.255.255.0

# sw-3 interface
iface eth2 inet static
        address 192.168.2.102
        netmask 255.255.255.0

# sw-4 interface
iface eth3 inet static
        address 192.168.3.103
        netmask 255.255.255.0
'
