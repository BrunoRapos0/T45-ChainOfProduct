#!/bin/bash

# Restart the network service
sudo /etc/init.d/networking restart

# Run the application
cd ./Participant

mvn exec:java -Dexec.mainClass="pt.tecnico.ChainOfProduct.Participant" -Dexec.args="192.168.3.103 8443 ./src/main/resources/certs/third_party.p12 ./src/main/resources/certs/third_party_truststore.jks"