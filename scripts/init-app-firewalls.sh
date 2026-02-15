#!/bin/bash

# Restart the network service
sudo /etc/init.d/networking restart

# Flush existing rules

sudo iptables -F
sudo iptables -t nat -F


# Set the default firewall policy to deny all incoming and forwarded traffic.
# This ensures that no network communication is allowed unless explicitly permitted.
# Outgoing traffic is allowed so the server can initiate connections (e.g., to the database).

sudo iptables -P INPUT DROP
sudo iptables -P FORWARD DROP
sudo iptables -P OUTPUT ACCEPT


# Allow all traffic on the loopback interface.
# This is required for local inter-process communication within the machine.

sudo iptables -A INPUT -i lo -j ACCEPT


# Allow packets that are part of already established or related connections.
# This enables the server to receive responses to connections it initiated
# (e.g., replies to API requests or database queries).
  
sudo iptables -A INPUT -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT


# Allow incoming TLS connections to the application API (port 8443)
# from each respective switch network interface.
# This permits secure communication between the application and clients
  
sudo iptables -A INPUT -i eth1 -p tcp -s 192.168.1.0/24 --dport 8443 -j ACCEPT
sudo iptables -A INPUT -i eth2 -p tcp -s 192.168.2.0/24 --dport 8443 -j ACCEPT
sudo iptables -A INPUT -i eth3 -p tcp -s 192.168.3.0/24 --dport 8443 -j ACCEPT


# Save the iptables changes.

sudo sh -c 'iptables-save > /etc/iptables/rules.v4'
sudo systemctl enable netfilter-persistent.service
sudo netfilter-persistent save
