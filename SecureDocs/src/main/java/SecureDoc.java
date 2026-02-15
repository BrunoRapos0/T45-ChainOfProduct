import com.google.gson.*;
import javax.crypto.*;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.FileWriter;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.spec.*;
import java.util.*;
import java.util.concurrent.Flow.Subscriber;

public class SecureDoc {

    private static final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    /** PROTECT: Secure a JSON document (sign, add nonce, encrypt) */
    public static void protect(String inputFile, String outputFile, String secretKeyFile, String privateKeyFile) throws Exception {
        // Load private key
        PrivateKey privateKey = loadPrivateKey(privateKeyFile);

        // Load or create JSON document
        try (
            FileReader reader = new FileReader(inputFile);
            FileWriter fileWriter = new FileWriter(outputFile);
            FileWriter secretKeyWriter = new FileWriter(secretKeyFile)
        ) {
            JsonObject jsonObject = gson.fromJson(reader, JsonObject.class);

            int id = jsonObject.get("txId").getAsInt();
            String buyer = jsonObject.get("buyer").getAsString();
            String seller = jsonObject.get("seller").getAsString();

            // Remove properties that do not need to be encrypted
            jsonObject.remove("txId");
            jsonObject.remove("buyer");
            jsonObject.remove("seller");
            
            SecureRandom random = new SecureRandom();
           
            // Generate secret key
            KeyGenerator keyGen = KeyGenerator.getInstance("AES");
            keyGen.init(256);
            SecretKey aesKey = keyGen.generateKey();

            // Store secret key
            Path filePath = Path.of(secretKeyFile);
            Files.writeString(filePath, Base64.getEncoder().encodeToString(aesKey.getEncoded()), StandardCharsets.UTF_8);

            // Generate random IV
            byte[] ivBytes = new byte[16];
            random.nextBytes(ivBytes);
            IvParameterSpec ivSpec = new IvParameterSpec(ivBytes);

            // Encrypt text with AES key
            Cipher aesCipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            aesCipher.init(Cipher.ENCRYPT_MODE, aesKey, ivSpec);
            byte[] encryptedText = aesCipher.doFinal(gson.toJson(jsonObject).getBytes());

            // Write final encrypted JSON
            JsonObject output = new JsonObject();
            output.addProperty("txId", id);
            output.addProperty("buyer", buyer);
            output.addProperty("seller", seller);
            output.addProperty("iv", Base64.getEncoder().encodeToString(ivBytes));
            output.addProperty("encryptedData", Base64.getEncoder().encodeToString(encryptedText));

            // Generate 16-byte nonce
            byte[] nonceBytes = new byte[16];
            random.nextBytes(nonceBytes);
            String nonce = Base64.getEncoder().encodeToString(nonceBytes);
            output.addProperty("nonce", nonce);

            // Sign JSON
            String jsonString = gson.toJson(output);
            byte[] signatureBytes = signData(jsonString.getBytes(), privateKey);
            String signatureBase64 = Base64.getEncoder().encodeToString(signatureBytes);
            output.addProperty("signature", signatureBase64);
            
            gson.toJson(output, fileWriter);
        }
    }

    /** UNPROTECT: Decrypt JSON document */
    public static void unprotect(String inputFile, String outputFile, String privateKeyFile, String aesKeyOutputFile) throws Exception {
        try (FileReader fileReader = new FileReader(inputFile); FileWriter fileWriter = new FileWriter(outputFile)) {
            JsonObject obj = gson.fromJson(fileReader, JsonObject.class);

            byte[] encryptedKey = Base64.getDecoder().decode(obj.get("wrappedKey").getAsString());
            byte[] ivBytes = Base64.getDecoder().decode(obj.get("iv").getAsString());
            byte[] encryptedText = Base64.getDecoder().decode(obj.get("encryptedData").getAsString());

            PrivateKey privKey = loadPrivateKey(privateKeyFile);

            // Decrypt AES key
            Cipher rsaCipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
            rsaCipher.init(Cipher.UNWRAP_MODE, privKey);
            byte[] aesKeyBytes = rsaCipher.unwrap(encryptedKey, "AES", Cipher.SECRET_KEY).getEncoded();

            // Save AES key
            String base64AesKey = Base64.getEncoder().encodeToString(aesKeyBytes);
            try (FileWriter keyWriter = new FileWriter(aesKeyOutputFile)) {
                keyWriter.write(base64AesKey);
            }
            
            SecretKey aesKey = new SecretKeySpec(aesKeyBytes, "AES");

            // Decrypt Content
            IvParameterSpec ivSpec = new IvParameterSpec(ivBytes);
            Cipher aesCipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            aesCipher.init(Cipher.DECRYPT_MODE, aesKey, ivSpec);
            byte[] jsonBytes = aesCipher.doFinal(encryptedText);

            JsonObject decryptedObj = gson.fromJson(new String(jsonBytes), JsonObject.class);

            // Create final object
            JsonObject finalObj = new JsonObject();
            finalObj.addProperty("txId", obj.get("txId").getAsInt());
            finalObj.addProperty("buyer", obj.get("buyer").getAsString());
            finalObj.addProperty("seller", obj.get("seller").getAsString());
            finalObj.addProperty("timestamp", decryptedObj.get("timestamp").getAsInt());
            finalObj.addProperty("product", decryptedObj.get("product").getAsString());
            finalObj.addProperty("units", decryptedObj.get("units").getAsInt());
            finalObj.addProperty("amount", decryptedObj.get("amount").getAsInt());

            gson.toJson(finalObj, fileWriter);
        }
    }

    /** CHECK: Verify signature and freshness of a document */
    public static boolean check(String inputFile, String publicKeyFile, String nonceFile) throws Exception {
        try (FileReader fileReader = new FileReader(inputFile)) {
            JsonObject document = gson.fromJson(fileReader, JsonObject.class);
            
            PublicKey publicKey = loadPublicKey(publicKeyFile);

            // Load previously used nonces
            Set<String> usedNonces = loadNonces(nonceFile);
            String nonceBase64 = document.get("nonce").getAsString();

            if (usedNonces.contains(nonceBase64)) {
                System.out.println("Replay detected! Document is NOT fresh.");
                return false;
            } else {
                saveNonceToFile(nonceBase64, nonceFile);
            }

            // Verify signature
            String signatureBase64 = document.get("signature").getAsString();
            byte[] signatureBytes = Base64.getDecoder().decode(signatureBase64);

            JsonObject copyForVerification = document.deepCopy();
            copyForVerification.remove("signature");
            copyForVerification.remove("wrappedKey");
            String jsonString = gson.toJson(copyForVerification);

            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(publicKey);
            sig.update(jsonString.getBytes());
            boolean valid = sig.verify(signatureBytes);

            if (valid) System.out.println("Signature matches!");
            else System.out.println("Signature does not match!");

            return valid;
        }
    }

    public static void protectKey(String secretKeyfile, String publicKeyFile, String outputFile) throws Exception {
        // Load public key
        PublicKey publicKey = loadPublicKey(publicKeyFile);

        // Load secret key
        byte[] secretKeyBytes = Files.readAllBytes(Paths.get(secretKeyfile));
        SecretKey secretKey = new SecretKeySpec(Base64.getDecoder().decode(secretKeyBytes), "AES");

        // Wrap secret key with RSA public key
        Cipher rsaCipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        rsaCipher.init(Cipher.WRAP_MODE, publicKey);
        byte[] wrappedKey = rsaCipher.wrap(secretKey);

        // Write wrapped key to txt file
        Path filePath = Path.of(outputFile);
        Files.writeString(filePath, Base64.getEncoder().encodeToString(wrappedKey), StandardCharsets.UTF_8);
    }

    // ---------------- Helper Methods ----------------

    private static PublicKey loadPublicKey(String filename) throws Exception {
        byte[] keyBytes = Files.readAllBytes(Paths.get(filename));
        X509EncodedKeySpec spec = new X509EncodedKeySpec(keyBytes);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePublic(spec);
    }

    private static PrivateKey loadPrivateKey(String filename) throws Exception {
        byte[] keyBytes = Files.readAllBytes(Paths.get(filename));
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePrivate(spec);
    }

    private static byte[] signData(byte[] data, PrivateKey privateKey) throws Exception {
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(privateKey);
        sig.update(data);
        return sig.sign();
    }

    public static Set<String> loadNonces(String filename) throws Exception {
        Set<String> nonces = new HashSet<>();
        if (Files.exists(Paths.get(filename))) {
            List<String> lines = Files.readAllLines(Paths.get(filename));
            for (String line : lines) {
                if (!line.isBlank()) nonces.add(line.trim());
            }
        }
        return nonces;
    }

    public static void saveNonceToFile(String nonceB64, String filename) throws IOException {
        Files.write(Paths.get(filename), (nonceB64 + System.lineSeparator()).getBytes(),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    // ---------------- Command Line Methods ----------------

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            // Interactive mode
            interactiveMode();
        } else {
            // Command-line mode
            executeCommand(args);
        }
    }

    private static void interactiveMode() {
        Scanner scanner = new Scanner(System.in);
        System.out.println("SecureDoc - Interactive Mode");
        System.out.println("Type 'help' for usage information or 'exit' to quit.\n");

        while (true) {
            System.out.print("secure-docs> ");
            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }

            String[] args = parseInput(input);
            
            if (args[0].equalsIgnoreCase("exit") || args[0].equalsIgnoreCase("quit")) {
                System.out.println("Exiting SecureDoc...");
                scanner.close();
                System.exit(0);
            } else if (args[0].equalsIgnoreCase("help")) {
                printUsage();
            } else {
                try {
                    executeCommand(args);
                } catch (Exception e) {
                    System.err.println("Error: " + e.getMessage());
                }
            }
            System.out.println();
        }
    }

    private static String[] parseInput(String input) {
        // Simple parsing: split by spaces but respect quotes
        List<String> args = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder current = new StringBuilder();
        
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ' ' && !inQuotes) {
                if (current.length() > 0) {
                    args.add(current.toString());
                    current = new StringBuilder();
                }
            } else {
                current.append(c);
            }
        }
        
        if (current.length() > 0) {
            args.add(current.toString());
        }
        
        return args.toArray(new String[0]);
    }

    private static void executeCommand(String[] args) throws Exception {
        if (args.length == 0) {
            printUsage();
            return;
        }

        String command = args[0];

        switch (command.toLowerCase()) {
            case "protect":
                if (args.length != 5) {
                    System.out.println("Usage: protect <input-file> <output-file> <private-key> <public-key>");
                    return;
                }
                protect(args[1], args[2], args[3], args[4]);
                System.out.println("Document protected successfully!");
                break;

            case "unprotect":
                if (args.length != 5) {
                    System.out.println("Usage: unprotect <input-file> <output-file> <private-key> <key-output-file>");
                    return;
                }
                unprotect(args[1], args[2], args[3], args[4]);
                System.out.println("Document unprotected successfully!");
                break;

            case "check":
                if (args.length != 4) {
                    System.out.println("Usage: check <input-file> <public-key> <nonce-file>");
                    return;
                }
                boolean valid = check(args[1], args[2], args[3]);
                if (!isInteractiveMode()) {
                    System.exit(valid ? 0 : 1);
                }
                break;

            case "protectkey":
                if (args.length != 4) {
                    System.out.println("Usage: protectkey <secret-key-file> <public-key> <output-file>");
                    return;
                }
                protectKey(args[1], args[2], args[3]);
                System.out.println("Secret key protected successfully!");
                break;

            case "exit":
            case "quit":
                System.out.println("Exiting SecureDoc...");
                System.exit(0);
                break;

            default:
                System.out.println("Unknown command: " + command);
                printUsage();
        }
    }

    private static boolean isInteractiveMode() {
        return System.console() != null || System.getProperty("interactive") != null;
    }

    private static void printUsage() {
        System.out.println("SecureDoc - Secure JSON Document Tool");
        System.out.println("\nUsage:");
        System.out.println("  protect <input-file> <output-file> <secret-key-file> <private-key>");
        System.out.println("    Sign and encrypt a JSON document");
        System.out.println("\n  unprotect <input-file> <output-file> <private-key> <key-output-file>");
        System.out.println("    Decrypt a protected JSON document");
        System.out.println("\n  check <input-file> <public-key> <nonce-file>");
        System.out.println("    Verify signature and check document freshness");
        System.out.println("\n  protectkey <secret-key-file> <public-key> <output-file>");
        System.out.println("    Protect (wrap) a secret key with an RSA public key");
        System.out.println("\n  help");
        System.out.println("    Show this help message");
        System.out.println("\n  exit | quit");
        System.out.println("    Exit the application");
        System.out.println("\nModes:");
        System.out.println("  Interactive mode: Run without arguments");
        System.out.println("  Command-line mode: Provide command and arguments");
        System.out.println("\nExamples:");
        System.err.println();
        System.err.println("==================================================");
        System.err.println("!  WARNING: INTERACTIVE MODE ENABLED");
        System.err.println("--------------------------------------------------");
        System.err.println("- Be aware of the current working directory");
        System.err.println("- File paths will be resolved relative to it");
        System.err.println("==================================================");
        System.err.println("Current Directory: " + System.getProperty("user.dir"));
        System.err.println();
        System.out.println("  secure-docs protect ../src/main/resources/objects/transaction-123.json ../src/main/resources/objects/protected-transaction-123.json ../src/main/resources/keys/123.secret ../src/main/resources/keys/seller.privkey");
        System.out.println("  unprotect ../src/main/resources/objects/transaction-123.json ../src/main/resources/objects/unprotected-transaction-123.json ../src/main/resources/keys/third_party.privkey ../src/main/resources/keys/123.secret");
        System.out.println("  secure-docs check ../src/main/resources/objects/transaction-123.json ../src/main/resources/keys/seller.pubkey ../src/main/resources/objs/nonces.txt");
        System.out.println("  protectkey ../src/main/resources/keys/123.secret ../src/main/resources/keys/third_party.pubkey ../src/main/resources/keys/protected_123_third_party.secret ");
    }
}