# T45 ChainOfProduct Project Read Me

## Team

| Number | Name              | User                             | E-mail                              |
| -------|-------------------|----------------------------------| ------------------------------------|
| 103191  | Bernardo Sousa     | <https://github.com/BernardoSousa03>   | <mailto:bernardo.de.sousa@tecnico.ulisboa.pt>   |
| 116382  | Bruno Raposo      | <https://github.com/BrunoRapos0>     | <mailto:bruno.santos.raposo@tecnico.ulisboa.pt>     |
| 116467  | Fábio Silva  | <https://github.com/FebioSilva> | <mailto:fabio.m.g.silva@tecnico.ulisboa.pt> |

![Bernardo Sousa](img/bernardo.jpg) ![Bruno Raposo](img/bruno.jpg) ![Fábio Silva](img/fabio.jpg)

## Contents

This repository contains documentation and source code for the *Network and Computer Security (SIRS)* project.

The [REPORT](REPORT.md) document provides a detailed overview of the key technical decisions and various components of the implemented project.
It offers insights into the rationale behind these choices, the project's architecture, and the impact of these decisions on the overall functionality and performance of the system.

This document presents installation and demonstration instructions.

## Installation

To see the project in action, it is necessary to setup a virtual environment, with 4 networks and 6 machines.  

The following diagram shows the networks and machines:

![Infrastructure Diagram](./img/Infrastructure.png)

📌 **Note:** For demonstration purposes, the Third Party is considered to be on the open Internet.

### Prerequisites

All the virtual machines are based on: Linux 64-bit, Kali 2025.3

[Download](https://cdimage.kali.org/) and [install](https://github.com/tecnico-sec/Setup/blob/master/KaliSetup.md) a virtual machine of Kali Linux 2025.3.  
Clone the base machine to create the other machines.

### Machine configurations

For each machine, there is an initialization script with the machine name, with prefix `init-` and suffix `.sh`, that installs all the necessary packages and makes all required configurations in the clean machine.

Inside each machine, use Git to obtain a copy of all the scripts and code.

```sh
$ git clone https://github.com/tecnico-sec/T45-ChainOfProduct.git
```

Next we have custom instructions for each machine.

#### Machine 1

This machine runs the Database (PostgreSQL 17.5)

Adapters to setup in the VM:
- Adapter 1: Internal network with name sw-1; Allow promiscuous mode for VMs only
- Adapter 2: Adapter with NAT

To install PostgreSQL in your machine, run the following commands:
```sh
# Update package list
$ sudo apt update

# Install PostgreSQL 17
$ sudo apt install postgresql-17 postgresql-contrib-17
```

After running these commands, the NAT adapter should be removed from the machine.

To start PostgreSQL, run the following commands:
```sh
# Start PostgreSQL service
$ sudo systemctl start postgresql@17-main

# Enable PostgreSQL to start on boot
$ sudo systemctl enable postgresql@17-main

# Check status
$ sudo systemctl status postgresql@17-main
```

To configure the database:

- Switch to postgres user and access PostgreSQL:
    ```sh
    $ sudo -u postgres psql
    ```

- Inside psql, create your database and user:
    ```sh
    CREATE DATABASE chainofproduct;
    ALTER USER postgres WITH PASSWORD 'changeit';
    GRANT ALL PRIVILEGES ON DATABASE chainofproduct TO postgres;
    ```

- To allow the database to listen for incoming requests from external addresses, uncomment and change the value of **listen_addresses**, in file **/etc/postgresql/17/main/postgresql.conf**, from localhost to *.

- To allow the database to accept TLS connections from the applicaion server, add the following line to the IPv4 local connections inside the file **/etc/postgresql/17/main/pg_hba.conf**:
    ```sh
    hostssl all all 192.168.0.0/24 scram-sha-256
    ```

- After changing the files, make sure to run this command in order to apply the changes:
    ```sh
    $ sudo systemctl restart postgresql
    ```

To configure the adapters of the VM run:
```sh
# Update /etc/network/interfaces
sudo bash -c 'cat <<EOL > /etc/network/interfaces
source /etc/network/interfaces.d/*

# The loopback network interface
auto lo eth0
iface lo inet loopback

# sw-1 interface
iface eth0 inet static
        address 192.168.0.10
        netmask 255.255.255.0
'

# Restart the network service
sudo /etc/init.d/networking restart
```

The expected results are that the PostgreSQL database is up and running.

If you receive the following message:
```sh
psql: error: connection to server on socket "/var/run/postgresql/.s.PGSQL.5432" failed: No such file or directory
        Is the server running locally and accepting connections on that socket?
```
when running the command:
```sh
$ sudo -u postgres psql
```
then it means the database is not running.

#### Machine 2

This machine runs the Authorization Server (Springboot, Maven and PostgreSQL)

Adapters to setup in the VM:
- Adapter 1: Internal network with name sw-1; Allow promiscuous mode for VMs only
- Adapter 2: Adapter with NAT

Copy the [init-auth.sh](./scripts/init-auth.sh) script, the [init-auth-withNat.sh](./scripts/init-auth-withNat.sh) script and the [Authorization](./Authorization) directory into the VM.

Configure the local database inside the machine:

- Install PostgreSQL on the machine:
    ```sh
    # Update package list
    $ sudo apt update
    # Install PostgreSQL 17
    $ sudo apt install postgresql-17 postgresql-contrib-17
    ```

- Start the PostgreSQL:
    ```sh
    # Start PostgreSQL service
    $ sudo systemctl start postgresql@17-main

    # Enable PostgreSQL to start on boot
    $ sudo systemctl enable postgresql@17-main

    # Check status
    $ sudo systemctl status postgresql@17-main
    ```

- Switch to postgres user and access PostgreSQL:
    ```sh
    $ sudo -u postgres psql
    ```

- Inside psql, create your database and user:
    ```sh
    CREATE DATABASE groupserver_db;
    ALTER USER postgres WITH PASSWORD 'changeit';
    GRANT ALL PRIVILEGES ON DATABASE chainofproductgroup TO postgres;
    ```

Run this command, in the Terminal of the VM, on the location you have saved the files to:
```sh
$ ./init-authorization-withNat.sh
```
⚠️ **Note:** `Make sure the Authorization directory is at the same level as the script`.

After running the script, the NAT adapter should be removed from the machine.

Finally run this script in the Terminal of the VM, on the location you have saved the files to:
```sh
$ ./init-authorization.sh
```
⚠️ **Note:** `Make sure the Authorization directory is at the same level as the script`.

The expected results are for the webserver to be running.

The loca database needs to be configured before this VM can run properly. If you get an exception or it crashed, you probably did not configure the database.

#### Machine 3

This machine runs the Application Server (Springboot and Maven)

Copy the [init-app.sh](./scripts/init-app.sh) and [init-app-withNat.sh](./scripts/init-app-withNat.sh) script and the [Application](./Application) directory into the VM.

Before setting up the adapters of the machine:

- Execute the VM with only a NAT adapter.

- Run this command, in the Terminal of the VM, on the location you have saved the files to:
    ```sh
    $ ./init-app-withNat.sh
    ```
    ⚠️ **Note:** `Make sure the Application directory is at the same level as the script`.

After it is done, remove the NAT adapter and setup the following adapter in the VM:
- Adapter 1: Internal network with name sw-1; Allow promiscuous mode for VMs only
- Adapter 2: Internal network with name sw-2; Allow promiscuous mode for VMs only
- Adapter 3: Internal network with name sw-3; Allow promiscuous mode for VMs only
- Adapter 4: Internal network with name sw-4; Allow promiscuous mode for VMs only

To configure the firewall rules, run this command, in the Terminal of the VM, on the location you have saved the files to:
```sh
$ ./init-app-firewalls.sh
```
⚠️ **Note:** `Make sure the Application directory is at the same level as the script`.

Finally, run this command to execute the application service:
```sh
$ ./init-app.sh
```

The expected results are for the webserver to be running.

The Database VM and Authorization Server VM have to be started before this VM can run properly. If you get an exception or it crashed, you probably did not follow the correct order of VMs to run.

#### Machine 4

This machine runs the Seller Application (Maven)

Adapters to setup in the VM:
- Adapter 1: Internal network with name sw-2; Allow promiscuous mode for VMs only
- Adapter 2: Adapter with NAT

Copy the [init-seller.sh](./scripts/init-seller.sh) script, [init-seller-withNat.sh](./scripts/init-seller-withNat.sh) and the [Participant](./Participant) directory into the VM.

⚠️ **Note:** Make sure you have removed the `buyer` and `third_party` directories from the [resources](./Participant/src/main/resources) folder, inside [Participant](./Participant), and extracted the files from `seller` into the resources directory, if you want this command to work.

Run this command, in the Terminal of the VM, on the location you have saved the files to:
```sh
$ ./init-seller-withNat.sh
```
⚠️ **Note:** `Make sure the Participant directory is at the same level as the script`.

❗**Warning:** Ignore the `No line found` exception during the build.

After running the script, the NAT adapter should be removed from the machine.

Finally run this script in the Terminal of the VM, on the location you have saved the files to:
```sh
$ ./init-seller.sh
```
⚠️ **Note:** `Make sure the Participant directory is at the same level as the script`.

The expected results are for the application to be running.

#### Machine 5

This machine runs the Buyer Application (Maven)

Adapters to setup in the VM:
- Adapter 1: Internal network with name sw-3; Allow promiscuous mode for VMs only
- Adapter 2: Adapter with NAT

Copy the [init-buyer.sh](./scripts/init-buyer.sh) script, the [init-buyer-withNat.sh](./scripts/init-buyer-withNat.sh) and the [Participant](./Participant) directory into the VM.

⚠️ **Note:** Make sure you have removed the `seller` and `third_party` directories from the [resources](./Participant/src/main/resources) folder, inside [Participant](./Participant), and extracted the files from `buyer` into the resources directory, if you want this command to work.

Run this command, in the Terminal of the VM, on the location you have saved the files to:
```sh
$ ./init-buyer-withNat.sh
```
⚠️ **Note:** `Make sure the Participant directory is at the same level as the script`.

❗**Warning:** Ignore the `No line found` exception during the build.

Finally run this script in the Terminal of the VM, on the location you have saved the files to:
```sh
$ ./init-buyer.sh
```
⚠️ **Note:** `Make sure the Participant directory is at the same level as the script`.

The expected results are for the application to be running.

#### Machine 6

This machine runs the Third Party Application (Maven)

Adapters to setup in the VM:
- Adapter 1: Internal network with name sw-4; Allow promiscuous mode for VMs only
- Adapter 2: Adapter with NAT

Copy the [init-third-party.sh](./scripts/init-third-party.sh) script, the [init-third-party-withNat.sh](./scripts/init-third-party-withNat.sh) and the [Participant](./Participant) directory into the VM.

⚠️ **Note:** Make sure you have removed the `buyer` and `seller` directories from the [resources](./Participant/src/main/resources) folder, inside [Participant](./Participant), and extracted the files from `third_party` into the resources directory, if you want this command to work.

Run this command, in the Terminal of the VM, on the location you have saved the files to:
```sh
$ ./init-third-party-withNat.sh
```
⚠️ **Note:** `Make sure the Participant directory is at the same level as the script`.

❗**Warning:** Ignore the `No line found` exception during the build.

Finally run this script in the Terminal of the VM, on the location you have saved the files to:
```sh
$ ./init-third-party.sh
```
⚠️ **Note:** `Make sure the Participant directory is at the same level as the script`.

The expected results are for the application to be running.

## Demonstration

Now that all the networks and machines are up and running, you should have your participants (Buyer, Seller and Third Party) applications running and showing all available commands:

![ParticipantOptions](./img/participant_options.png)

As the seller we can register a transaction:

![RegisterTransaction](./img/register_transaction.png)

Note that the original transaction object is protected using the SecureDocs library (whose jar is stored in the `Participant` directory). The resulting object is then modified to include the symmetric key wrapped with the Buyer’s public key. This modified object is what is sent to the server application.

The following image demonstrates that communication between the seller and the server is secured using TLS, as in all remaining communications:

![WireShark](./img/wireshark_seller_app.png)

As the seller, again, we can create a group, composed by the Buyer and the Third Party:

![CreateGroup](./img/create_group.png)

Then, still as the seller, we grant the created group access to transaction 123:

![GrantAccess](./img/grant_access.png)

With access, the Third Party can now get the protected transaction 123 from our server application:

![GetTransaction](./img/get_transaction.png)

This is the retrieved object:

![RetrievedTransaction](./img/retrieved_transaction.png)

As shown, the information is encrypted at rest, ensuring that the server never has access to the sensitive transaction data. Also, by storing the symmetric key encrypted with the receiver’s public key, only the intended recipient is able to decrypt the stored ciphertext.

Since the seller is the owner of the created group, he can add or remove members from it:

![MemberRemoval](./img/member_removal.png)

If the recent removed member tries to retrieve the same transaction, it's denied access:

![DeniedRetrieval](./img/denied_retrieval.png)

As the Buyer we can share with whom the other participant, the Seller, shared the transaction with:

![GetSharingHistory](./img/get_sharing_history.png)

Although the Buyer also owns the transaction 123, he doesn't own the group with access to it, therefore he cannot manipulate it:

![DeniedOwnership](./img/denied_ownership.png)

This concludes the demonstration.

## Additional Information

### Links to Used Tools and Libraries

- [Java 11.0.16.1](https://openjdk.java.net/)
- [Maven 3.9.5](https://maven.apache.org/)
- [Springboot 4.0.1](https://spring.io/projects/spring-boot)
- [PostgreSQL 17](https://www.postgresql.org/)

### Versioning

We use [SemVer](http://semver.org/) for versioning.  

### License

This project is licensed under the MIT License - see the [LICENSE.txt](LICENSE.txt) for details.

----
END OF README