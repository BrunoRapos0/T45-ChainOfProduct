#!/bin/bash

# Update and Install needed packages
sudo apt update

sudo apt install iptables-persistent

sudo apt install openjdk-21-jdk -y

sudo apt install maven

# Compile the application
cd ./Participant
mvn clean compile

# Run the Participant in background
mvn exec:java \
  -Dexec.mainClass="pt.tecnico.ChainOfProduct.Participant" \
  -Dexec.args="192.168.3.103 8443 ./src/main/resources/certs/third_party.p12 ./src/main/resources/certs/third_party_truststore.jks" &

APP_PID=$!

# Wait for the app to run (adjust if needed)
sleep 20

# Stop the application
echo "Stopping Participant..."
kill $APP_PID

# Update /etc/network/interfaces
sudo bash -c 'cat <<EOL > /etc/network/interfaces
source /etc/network/interfaces.d/*

# The loopback network interface
auto lo eth0
iface lo inet loopback

# sw-4 interface
iface eth0 inet static
        address 192.168.3.10
        netmask 255.255.255.0
'

# Restart the network service
sudo /etc/init.d/networking restart
