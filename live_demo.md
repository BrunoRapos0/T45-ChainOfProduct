
1. Register Transaction
- path : ./src/main/resources/objects/protected_transaction_123_dto.json

2. Analyze Wireshark to confirm that the communication is encrypted using TLS.

3. Get Transaction 123 (on Buyer) Success
- 123

4. Get Transaction 123 (on Third Party) Fail
- 123

5. Create Group of partners with access to Transaction 123
- path : ./src/main/resources/objects/create_group_partners_of_samchunga.json

6. Grant access to Transaction 123 to Group of partners
- path : ./src/main/resources/objects/grant_access_to_partners_of_samchunga.json

7. Get Transaction 123 (on Third Party) Success
- 123

8. Get sharing history of Seller (on Buyer) for Transaction 123
- Seller
- 123