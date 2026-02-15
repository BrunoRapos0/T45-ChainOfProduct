#!/bin/bash

# Restart the network service
sudo /etc/init.d/networking restart

# Run the application
cd ./Participant

mvn exec:java -Dexec.mainClass="pt.tecnico.ChainOfProduct.Participant" -Dexec.args="192.168.2.102 8443 ./src/main/resources/certs/buyer.p12 ./src/main/resources/certs/buyer_truststore.jks"
