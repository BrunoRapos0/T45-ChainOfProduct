# T45 ChainOfProduct Project Report

## Cover Page

**Group ID:** T45  

**Group Members:**

| Number | Name           | GitHub Profile | E-mail |
|--------|----------------|----------------|--------|
| 103191 | Bernardo Sousa | [BernardoSousa03](https://github.com/BernardoSousa03) | [bernardo.de.sousa@tecnico.ulisboa.pt](mailto:bernardo.de.sousa@tecnico.ulisboa.pt) |
| 116382 | Bruno Raposo   | [BrunoRapos0](https://github.com/BrunoRapos0)       | [bruno.santos.raposo@tecnico.ulisboa.pt](mailto:bruno.santos.raposo@tecnico.ulisboa.pt) |
| 116467 | Fábio Silva    | [FebioSilva](https://github.com/FebioSilva)         | [fabio.m.g.silva@tecnico.ulisboa.pt](mailto:fabio.m.g.silva@tecnico.ulisboa.pt) |

**Chosen Scenario:** Chain of Product

--- 

## Index

1. [Introduction](#1-introduction)

2. [Project Development](#2-project-development)
   - [2.1 Assumptions](#21-assumptions)
   - [2.2 Secure Document Format](#22-secure-document-format)
     - [2.2.1 Design](#221-design)
     - [2.2.2 Implementation](#222-implementation)
   - [2.3 Infrastructure](#23-infrastructure)
       - [2.3.1 Network and Machine Setup](#231-network-and-machine-setup)
       - [2.3.2 Server Communication Security](#232-server-communication-security)
   - [2.4 Security Challenge](#24-security-challenge)
       - [2.4.1 Challenge Overview](#241-challenge-overview)
         - [2.4.2 Threat Model](#242-threat-model)
         - [2.4.3 Solution Design and Implementation](#243-solution-design-and-implementation)


3. [Conclusion](#3-conclusion)

4. [Bibliography](#4-bibliography)

---

## 1. Introduction

This project addresses the secure management and controlled disclosure of transactions in a **Chain of Product (CoP)** scenario, where multiple independent companies participate in the production and delivery of goods. Due to the lack of mutual trust between participants, transaction data must be protected against unauthorized access, tampering, and replay, while still allowing selective sharing with approved third parties.

The solution follows the three main stages defined in the SIRS project. First, a custom cryptographic library (**SecureDoc**) was designed and implemented to protect transaction documents using hybrid encryption, digital signatures, and nonces. Second, a virtualized infrastructure was deployed with isolated networks for each participant and backend service, enforcing strict firewall rules and securing all communications using **mutual TLS (mTLS)**. Finally, the selected security challenge extends the system with **group-based transaction disclosure**, allowing transactions to be shared with dynamic sets of partners while preserving confidentiality, integrity, and accountability.

---

## 2. Project Development

#### Cryptographic Material and Initial Key Distribution

Each entity participating in the system possesses the following cryptographic material:

- A long-term **RSA key pair** used for digital signatures and another **RSA key pair** for symmetric key protection.
- An **X.509 certificate** signed by a trusted Certificate Authority (CA), binding the entity’s identity to its public key.

The following assumptions regarding key distribution are made:

- Each entity has the same CA has a truststore containing the CA’s public key, allowing them to verify each other’s certificates.
- Each entity securely stores its own private keys, which never leave the local machine.
- Symmetric keys used to encrypt transaction contents are generated per transaction and distributed only through RSA key wrapping.
- No dynamic public-key exchange occurs during system operation; all trust relationships are established beforehand.


### 2.1 Assumptions

-  We assume that the participants of the transaction have already agreed on the terms of the transaction.
-  We assume that the creation of the transaction is initiated by the seller and that they agreed that the seller will share the transaction through the application instead of sharing it directly with the buyer.
-  We assume that the creator of the transaction, stores it somewhere else. (Not needing to get the transaction from our server).
- We assume that each entity with whom the transaction is shared, stores the symmetric key used to encrypt/decrypt the transaction details.
-  We assume that the public keys of all the participants are shared beforehand in a secure way.
-  We assume that the third party requests authorization to see a transaction to one of the participants of the transaction outside our system.
-  We assume that the JSON files are created by the participants of the transaction and that they are well formatted.
-  We assume that the only relevant fields to be protected in the transaction are: timestamp, product, units and amount. It's irrelevant for us if an attacker by any chance gets to know the id of the transaction, the buyer or the seller.


---

### 2.2. Secure Document Format

### 2.2.1. Design

#### Transaction Storage Format (Server)

```JSON
    {
        "id": 123,
        "seller": "Ching Chong Extractions",
        "buyer": "Lays Chips",
        "iv": "<Random IV bytes>",
        "encrypted_data": "<Plain text encrypted with secret key>",
        "nonce": "<Random bytes to ensure freshness>",
        "signature": "<Digital signature of the criptogram from the sender>"
    }
```

#### Design Rationale

- **Plaintext fields (`id`, `seller`, `buyer`)**: Allow the server to index and retrieve transactions without learning sensitive business details, allowing for efficient query and management.  
- **Encrypted fields (`timestamp`, `product`, `units`, `amount`)**: Grouped inside `encrypted_data` and protected using symmetric encryption for confidentiality.  
- **Random IV**: Generated for each transaction to ensure semantic security and prevent pattern leakage.  
- **Nonce**: Ensures freshness and protects against replay attacks. Covered by the digital signature to prevent reusage.  
- **Signature**: Generated over the encrypted payload and metadata, ensuring integrity, authenticity, and non-repudiation. Any authorized recipient can verify the sender and detect alterations.  
- **Server trust model**: The server stores the document but cannot decrypt its contents, reducing its required trust level.

---

#### Decrypted Transaction Format (Authorized Participant)

After decryption and verification by an authorized participant, the transaction contains the original fields:

```JSON
    {
        "id": 123,
        "timestamp": 17663363400,
        "seller": "Ching Chong Extractions",
        "buyer": "Lays Chips",
        "product": "Indium", 
        "units": 40000,
        "amount": 90000000,
    }
```

#### Design Rationale

- Mirrors the original business document and is only reconstructed locally after decryption.  
- Sensitive fields are never transmitted in plaintext; they exist only at trusted endpoints.  
- Separating protected and unprotected representations avoids accidental leakage and simplifies validation logic.

---

#### Authorization Message (Participant → Server)

When a transaction is shared, an authorization message is sent to the server containing:
```JSON
    {
        "id": 123,
        "shared_with": "<Entity whose transaction is being shared with>",
        "wrapping_by": "<Participant of the requested transaction that is sharing it>",
        "wrapped_key": "<Secret key used in the transaction, encrypted with recipient's public key>"
    }
```

#### Design Rationale

- **`id` field**: Identifies the transaction being shared.  
- **`shared_with` and `wrapping_by` fields**: Explicitly state who is receiving access and who authorized it, enabling to see the history of shares, that's why these fields are in plaintext.
- **`wrapped_key`**: Contains the symmetric key used to encrypt the transaction, encrypted with the recipient’s public key. Only the authorized recipient can decrypt the transaction.  
- **Server role**: Acts only as a relay and never learns the symmetric key, preserving end-to-end confidentiality.

---

#### Encrypted Transaction Delivery (Server → Third Party)

The server delivers the encrypted transaction with fields:

```JSON
    {
        "id": 123,
        "seller": "Ching Chong Extractions",
        "buyer": "Lays Chips",
        "iv": "<Random IV bytes>",
        "encrypted_data": "<Plain text encrypted with secret key>",
        "nonce": "<Random bytes to ensure freshness>",
        "signature": "<Digital signature of the criptogram from the sender>",
        "wrapped_key": "<Secret key used in the transaction, encrypted with recipient's public key>"
    }
```

#### Design Rationale

- The encrypted transaction is forwarded without modification, preserving the original sender’s signature and ensuring end-to-end integrity.  
- Inclusion of `wrapped_key` allows the third party to decrypt the transaction without additional interaction with the original participants.  
- By reusing the original signature and nonce, the third party can independently verify authenticity and freshness, without trusting the server.

---

#### Summary of Design Choices

- Confidential information is never exposed to the application server.  
- Only explicitly authorized entities can access transaction contents.  
- Integrity and authenticity are verifiable at every stage.  
- Replay and substitution attacks are mitigated through nonces and signatures.  

This secure document format aligns with the decentralized trust model required by the project specifications, enabling controlled sharing of sensitive transaction data while maintaining strong security guarantees.

---

### 2.2.2. Implementation
The **SecureDoc** library was implemented in **Java**, providing a set of functions to securely manage transaction JSON documents. The implementation ensures **confidentiality, authenticity, integrity, and freshness** while supporting controlled key distribution.

---

#### Public-Key Cryptography Details

RSA is used both for digital signatures and for symmetric key protection. The system uses the following cryptographic parameters:

- **RSA key size:** 1024 bits
- **Signature algorithm:** SHA-256 with RSA (PKCS#1 v1.5)
- **Key wrapping scheme:** RSA/ECB/PKCS1Padding

RSA is used exclusively for signing transaction documents and for wrapping symmetric AES keys. 

***Although RSA-1024 is not considered secure by modern standards, it was used to simplify the implementation. In a production system, RSA-2048 or higher would be required.***


The library provides four main operations:

1. **Protecting a Transaction (`protect`)**  
   - Reads a transaction JSON file containing sensitive fields (timestamp, product, units, amount) and non-sensitive metadata (id, buyer, seller).  
   - Generates a **random AES-256 key** and a **16-byte IV** to encrypt the sensitive fields using **AES/CBC/PKCS5Padding**.  
   - Produces a **nonce** for freshness.  
   - Signs the resulting JSON (including encrypted data and nonce) with the creator's private RSA key to guarantee **authenticity**.  
   - Stores the protected JSON and AES key in files.
   
---

2. **Unprotecting a Transaction (`unprotect`)**  
   - Loads an encrypted JSON document.  
   - Retrieves the **wrapped AES key** and unwraps it using the recipient's private RSA key.  
   - Decrypts the sensitive payload using the AES key and IV.  
   - Reconstructs the original transaction JSON with all fields (id, buyer, seller, timestamp, product, units, amount).  

---

3. **Verifying a Transaction (`check`)**
   - Checks **nonce freshness**.
   - Verifies the **digital signature** using the sender’s public RSA key.    
   - Returns `true` if the signature is valid and the document is fresh, `false` otherwise.

   #### Nonce Freshness and Replay Protection

   Nonce freshness verification is implemented using a persistent local storage mechanism.

   Each authorized participant maintains a file containing all previously accepted nonces. When a transaction is verified:

   - The nonce contained in the document is compared against the stored set of nonces.
   - If the nonce already exists, the transaction is rejected as a replay attack.
   - If the nonce is new, it is appended to the nonce file and the transaction is accepted.

---

4. **Protecting a Secret Key (`protectKey`)**  
   - Wraps an AES secret key with a recipient's **RSA public key** for secure distribution. 
   - The wrapped key is stored in a separate file and can be sent along with the transaction JSON.

---

### 2.3. Infrastructure

![Infrastructure Diagram](./img/Infrastructure.png)
Figure 2: Infrastructure Diagram

### 2.3.1. Network and Machine Setup

The architecture of the system was designed to ensure secure communication between participants, the application, the database, the authorization server, and the third party.

The system is deployed across multiple isolated virtual networks, each hosting one or more key components:

- **Participant Networks:**  
  - The Seller (192.168.1.10) and Buyer (192.168.2.10) are placed in separate virtual networks, connected through dedicated switches (sw-2 and sw-3).  
  - Isolation of participants prevents lateral movement in case one network is compromised and limits the exposure of sensitive data.

- **Third Party Network:**  
  - The Third Party (192.168.3.10) is placed in a dedicated and isolated network segment, representing an external and partially untrusted entity.
  - It connects to the system exclusively through the Application Server via switch sw-4.
  - The Third Party has no direct network access to other participants, the database, or the authorization server.

- **Application Server (Multihomed Host):**  
  - The Application Server is a multihomed machine with one network interface in each participant and server subnet:
    - 192.168.0.0/24 (Database and Authorization Server)
    - 192.168.1.0/24 (Seller)
    - 192.168.2.0/24 (Buyer)
    - 192.168.3.0/24 (Third Party)
  - This design allows the application to act as the sole controlled communication point between otherwise isolated networks.

  - A firewall is enforced on the application server to strictly regulate traffic:
    - Incoming connections are accepted **only** from the Seller, Buyer, and Third Party subnets.
    - The application server only initiates outgoing connections to the Database and Authorization Server.
    - Any other incoming or outgoing traffic is explicitly denied.

  - The application server does not forward traffic between networks at the IP level, preventing it from acting as a general-purpose router. All interactions are mediated through the application logic itself.

  - This setup ensures that participants cannot directly communicate with each other, nor access backend services, enforcing strong network-level isolation and centralized access control.

**Architectural Considerations and Limitations**

   While the implemented solution provides strong security guarantees, we acknowledge that the architecture could be further improved by introducing **dedicated gateway machines per subnet**. In the current design, the Application Server is directly exposed to connections from multiple external networks (Seller, Buyer, and Third Party), relying on firewall rules and mTLS to enforce access control.

   A more robust approach would involve placing a **gateway or reverse proxy** in front of each external subnet. These gateways would terminate incoming misbehaved connections before they reach the Application Server.
   Such a design would provide additional benefits:

   - **DDoS mitigation:** Attacks originating from a specific subnet would be contained at its respective gateway, preventing the Application Server from becoming a bottleneck or a single point of failure.
   - **Fault isolation:** Malicious or misbehaving clients in one subnet would not affect the availability of services for other participants.
   - **Simplified policy enforcement:** Security rules and rate-limiting policies could be applied at the gateway level, reducing complexity on the Application Server itself.

   Despite these advantages, this approach was not adopted due to the increased operational complexity and infrastructure overhead it introduces. For the scope of this project, we opted for a simpler architecture that still ensures strong security properties through strict firewall rules, universal mTLS enforcement, and application-layer cryptographic protections.

**Security Measures and Communication:**  
- **Mutual Authentication:** Servers and clients hold certificates signed by a trusted Certificate Authority (CA), which are used for mutual TLS authentication. We decided to use mutual TLS to ensure that both parties in the communication can verify each other's identities before exchanging sensitive information.
- **Controlled Connectivity:** The application server does not accept unsolicited connections and only communicates with known entities. This setup prevents attackers from directly reaching critical components.  
- **Segmentation and Firewalls:** Isolating participants and servers into separate subnets, combined with strict firewall rules, reduces the attack surface and enforces the principle of least privilege. 

---

### 2.3.2. Server Communication Security

All communications in the infrastructure are protected using **mutual TLS (mTLS)**, ensuring confidentiality, integrity, and *bidirectional authentication* between all communicating entities. This decision was driven by the need to securely interconnect multiple isolated networks containing partially trusted and untrusted participants.

**Mutual TLS (mTLS):**  
Every communication channel in the system enforces mTLS, including:
- Seller ↔ Application Server  
- Buyer ↔ Application Server  
- Third Party ↔ Application Server  
- Application Server ↔ Database  
- Application Server ↔ Groups Server  

With mTLS, both endpoints authenticate each other using X.509 certificates during the TLS handshake. This prevents unauthorized machines from establishing connections, even if they are present on an allowed network segment.

**Trust Model and Certificate Authority:**  
A flat trust model is used, relying on a single Certificate Authority (CA) to sign all certificates in the system. Each entity possesses:
- A private key
- A public-key certificate signed by the CA

The CA’s public key is distributed to all entities before deployment and stored in their respective truststores. This allows all participants to authenticate each other without requiring direct key exchanges.

**Firewall and Network-Level Restrictions:**  
mTLS is complemented by strict firewall rules, particularly on the Application Server:
- Incoming connections are accepted only from the Seller, Buyer, and Third Party networks.
- Outgoing connections are restricted exclusively to the Database and Groups Server.
- Even if a valid certificate is compromised, network-level filtering limits the attacker’s reach.

This layered approach ensures that access is constrained both cryptographically and topologically.


**Key Distribution Assumptions:**  
- Certificates and CA public keys are securely distributed before system operation.
- Private keys never leave their respective machines.
- Symmetric keys are never transmitted in plaintext and are distributed only through RSA key wrapping.


**Challenges Encountered**

A significant challenge was maintaining secure authentication across multiple isolated networks while avoiding implicit trust based solely on network location. This was resolved by enforcing mTLS universally, ensuring that every entity is authenticated cryptographically regardless of its network position.

Additionally, combining mTLS with application-layer protections (SecureDoc signatures, nonces, and encryption) required careful coordination to avoid redundancy while still providing defense in depth. The final design successfully integrates transport-layer and application-layer security mechanisms without overlap or conflict.

---

### 2.4. Security Challenge

### 2.4.1. Challenge Overview

The new requirement was to introduce the concept of groups of partners where a transaction can now be disclosed to a group, instead of an individual partner. When disclosed, all partners of the group can read and validate the transaction information. A separate server must dynamically track groups and members to enforce the rules valid at the moment.

This new requirement impacted our original design in the following ways:
- No more individual transaction sharing (This means that the sharing of a transaction must always be made with groups, even if it's a group of one business partner)
- Creation of a new server that will store all created groups and track which partners have access to which transaction based on the groups they are members of.
- The authorization check will no longer verify if there is an authorization entry on the access list. Now, our application asks the Authorization server to check if the partner trying to get a transaction is part of a group with access to said transaction.


### 2.4.2. Threat Model

In our scenario, the system operates in an environment where participants are mutually untrusted and communicate over potentially hostile networks. A comprehensive threat model is therefore required to identify potential attack vectors and justify the layered security mechanisms adopted in the system.

Threats may originate from external attackers, malicious or compromised participants, same-subnet adversaries, or honest-but-curious infrastructure components. These actors may attempt to intercept communications, replay previously valid messages, tamper with stored or transmitted data, or access transaction contents without proper authorization.

#### Threat Actors

The following threat actors are considered:

- **External network attackers**  
  Adversaries without valid credentials or certificates, capable of eavesdropping, injecting, replaying, or modifying network traffic.

- **Same-subnet adversaries**  
  Malicious participants located in the same subnet who can inspect or capture network traffic exchanged by other entities.

- **Malicious or compromised participants**  
  Legitimate entities (Seller, Buyer, or Third Party) possessing valid certificates but attempting to exceed their authorized privileges.

- **Honest-but-curious servers**  
  The Application Server, which correctly follows the protocol but must not be trusted with plaintext transaction contents.

- **Insider threats**  
  Backend administrators or services with access to internal components attempting to inspect or misuse stored data.

#### Trust and Deployment Assumptions

- Private keys are securely stored and never leave participant machines.
- The Certificate Authority (CA) is trusted and uncompromised.
- The network infrastructure is considered untrusted.

#### Attacker Capabilities and Limitations

An attacker may:

- Monitor and replay network traffic.
- Attempt man-in-the-middle attacks.
- Access encrypted data stored on the Application Server.
- Possess valid credentials if a participant is compromised.

An attacker cannot:

- Break cryptographic primitives (AES, RSA, SHA-256).
- Decrypt transaction contents without the symmetric key.
- Forge digital signatures without the private key.
- Bypass firewall rules or network segmentation.

#### Threats and Mitigations

| Threat | Impact | Mitigation |
|------|--------|------------|
| Same-subnet sniffing | Data leakage | mTLS and encrypted payloads |
| Replay attacks | Unauthorized actions | Nonces and freshness checks |
| Data tampering | Transaction corruption | Digital signatures |
| Server-side inspection | Business intelligence leakage | End-to-end encryption |
| Unauthorized access | Privacy violation | Per-transaction symmetric keys |
| Lateral movement | System compromise | Network segmentation and firewalls |
| Malicious or negligent legitimate participant | Injection of incorrect or fraudulent transaction data; business disputes | Digital signatures ensure non-repudiation and traceability to the sender |

#### Defense in Depth

The system applies multiple layers of security:

- **Network layer:** Isolated subnets and strict firewall rules.
- **Transport layer:** Mutual TLS with CA-signed certificates.
- **Application layer:** Authorization enforced by servers.
- **Cryptographic layer:** Signed and encrypted documents.

#### Summary

By combining network isolation, transport-level authentication, and application-layer cryptography, the system ensures that no single compromised layer is sufficient to violate confidentiality, integrity, or authorization guarantees.

### 2.4.3. Solution Design and Implementation

To support scalable and fine-grained authorization, the system introduces
group-based access management. These routes allow participants to create,
manage, and revoke access groups associated with transactions.

All routes are protected using **mutual TLS (mTLS)**. The authenticated client
identity is extracted from the TLS certificate and used to enforce **group
ownership and authorization rules**, only the owner of a group can modify its membership or access rights.

6 new endpoints were created:
   - **Create Group**: Creates a new access group and assigns an owner and initial members.
   - **Remove Group**: Deletes an existing access group;
   - **Add Member**: Adds a new member to an existing group and creates the corresponding access records for authorized transactions.
   - **Remove Member**: Removes a member from a group.
   - **Grant Transaction Access**: Grants a group access to one specific transaction. Access records are created for each authorized member.
   - **Revoke Transaction Access**: Revokes a group’s access to a specific transaction. 
---

## 3. Conclusion

This project successfully designed and implemented a secure system for managing and selectively disclosing transactions in a Chain of Product scenario involving mutually untrusted participants.

The main achievements include:
- The design and implementation of the SecureDoc cryptographic library, which ensures confidentiality, integrity, authenticity, and freshness of transaction documents
- The deployment of a segmented and hardened infrastructure with strict firewall rules and universal mutual TLS (mTLS)
- And the extension of the system to support group-based transaction disclosure through a dedicated authorization server.

All security requirements defined for the system were fully satisfied:
- SR1 (Confidentiality) was achieved by encrypting all sensitive transaction fields using symmetric encryption and distributing decryption keys exclusively to authorized entities through RSA key wrapping; as a result, only the seller, the buyer, and explicitly authorized third parties are able to access transaction contents, while the application server remains unable to decrypt them;
- SR2 (Authentication) was ensured by enforcing mutual TLS on all communications and by restricting transaction sharing operations to authenticated sellers and buyers, preventing unauthorized entities from disclosing transaction data;
- SR3 (Integrity 1) was satisfied through the use of digital signatures over the encrypted transaction payload and associated metadata, allowing both seller and buyer to verify that the transaction information was not altered in transit or storage;
- SR4 (Integrity 2) was fulfilled by maintaining explicit authorization records allowing each participant to verify with whom a transaction was shared and ensuring accountability for all disclosure actions.

One enhancement could be considered in future work. Implement a dedicated gateway or reverse-proxy machines per subnet to improve fault isolation and DDoS resistance. Also, upgrading cryptographic primitives to stronger standards (e.g., RSA-2048 or ECC) would enhance long-term security. 

In conclusion, this project provided valuable hands-on experience in designing and integrating cryptographic mechanisms, secure network architectures, and authorization models in a small, but realistic, distributed setting. It demonstrated how multiple layers of security can be combined to build a trustworthy system among untrusted parties, reinforcing the importance of defense in depth and careful threat modeling in secure system design.


## 4. Bibliography

1. Rescorla, E.  
   **HTTP Over TLS**.  
   *IETF RFC 2818*, 2000.  
   https://datatracker.ietf.org/doc/html/rfc2818

2. National Institute of Standards and Technology (NIST).  
   **Advanced Encryption Standard (AES)**.  
   *FIPS PUB 197*, 2001.  
   https://nvlpubs.nist.gov/nistpubs/FIPS/NIST.FIPS.197.pdf

3. OpenSSL Project.  
   **Mutual TLS Authentication**.  
   *OpenSSL Documentation*.  
   https://www.openssl.org/docs/manmaster/man7/ssl.html

----
END OF REPORT
