# How to install PostgreSQL on virtual machine
```
## Update package list
sudo apt update

## Install PostgreSQL 17
sudo apt install postgresql-17 postgresql-contrib-17

## Start PostgreSQL service
sudo systemctl start postgresql

## Enable PostgreSQL to start on boot
sudo systemctl enable postgresql

## Check status
sudo systemctl status postgresql

## Switch to postgres user and access PostgreSQL
sudo -u postgres psql

## Inside psql, create your database and user
CREATE DATABASE chainofproduct;
ALTER USER postgres WITH PASSWORD 'changeit';

GRANT ALL PRIVILEGES ON DATABASE chainofproduct TO postgres;
\q

## Uncomment and change the value of listen_addresses, in file /etc/postgresql/17/main/postgresql.conf, from localhost to *

## Add the following line to the IPv4 local connections inside the file /etc/postgresql/17/main/pg_hba.conf:
hostssl all all 192.168.0.0/24 scram-sha-256

## After changing the files, make sure to run this command in order to apply the changes:
sudo systemctl restart postgresql

```
# Runing the server

You need to set the environment variables in the .env file then run the following commands

```
export $(cat .env | xargs)

mvn clean spring-boot:run
```
