#!/bin/bash

# Restart the network service
sudo /etc/init.d/networking restart

# Run the application
cd ./Participant

mvn exec:java -Dexec.mainClass="pt.tecnico.ChainOfProduct.Participant" -Dexec.args="192.168.1.101 8443 ./src/main/resources/certs/seller.p12 ./src/main/resources/certs/seller_truststore.jks"