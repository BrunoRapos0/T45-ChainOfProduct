package pt.tecnico.ChainOfProduct;

import okhttp3.*;
import org.json.JSONObject;
import org.json.JSONTokener;

import javax.net.ssl.*;
import java.io.FileInputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Scanner;

public class Participant {

    private static OkHttpClient buildHttpClient(String keyStorePath, String trustStorePath, String password) throws Exception {
        // Load client PKCS12
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        keyStore.load(new FileInputStream(keyStorePath), password.toCharArray());
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keyStore, password.toCharArray());

        // Load truststore (JKS)
        KeyStore trustStore = KeyStore.getInstance("JKS");
        trustStore.load(new FileInputStream(trustStorePath), password.toCharArray());
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(trustStore);

        // SSL context for mTLS
        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);

        // Build OkHttp client with hostname verification bypass
        return new OkHttpClient.Builder()
                .sslSocketFactory(sslContext.getSocketFactory(), (X509TrustManager) tmf.getTrustManagers()[0])
                .hostnameVerifier((hostname, session) -> true) // bypass SAN hostname verification
                .callTimeout(Duration.ofSeconds(30))
                .build();
    }

    public static void main(String[] args) throws Exception {
        String serverIP = args[0];
        String serverPort = args[1];
        String keyStorePath = args[2];
        String trustStorePath = args[3];
        String password = "changeme";

        OkHttpClient client = buildHttpClient(keyStorePath, trustStorePath, password);
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.println("""
                    Select an option:
                        0 - Register Transaction
                        1 - Share Transaction
                        2 - Get Transaction
                        3 - Display Sharing History
                        4 - Exit
                    """);

            String option = scanner.nextLine();
            switch (option) {
                case "0" -> registerTransaction(scanner, serverIP, serverPort, client);
                case "1" -> manageGroups(scanner, serverIP, serverPort, client);
                case "2" -> getTransaction(scanner, serverIP, serverPort, client);
                case "3" -> getSharingHistory(scanner, serverIP, serverPort, client);
                case "4" -> {
                    System.out.println("Exiting...");
                    scanner.close();
                    return;
                }
                default -> System.out.println("Invalid option. Please try again.");
            }
        }
    }

    private static void registerTransaction(Scanner scanner, String serverIP, String serverPort, OkHttpClient client) {
        try {
            System.out.println("Insert JSON file path to send:");
            String jsonFilePath = scanner.nextLine();
            JSONObject jsonObject = new JSONObject(new JSONTokener(new FileInputStream(jsonFilePath)));
            String jsonBody = jsonObject.toString();

            String url = "https://" + serverIP + ":" + serverPort + "/api/documents";

            Request request = new Request.Builder()
                    .url(url)
                    .post(RequestBody.create(jsonBody, MediaType.get("application/json")))
                    .build();

            try (Response response = client.newCall(request).execute()) {
                System.out.println(response.code());
                System.out.println(response.body().string());
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void getTransaction(Scanner scanner, String serverIP, String serverPort, OkHttpClient client) {
        try {
            System.out.println("Enter Transaction ID:");
            String transactionId = scanner.nextLine();

            String url = "https://" + serverIP + ":" + serverPort + "/api/documents/" + transactionId;

            Request request = new Request.Builder()
                    .url(url)
                    .get()
                    .build();

            try (Response response = client.newCall(request).execute()) {
                int statusCode = response.code();
                System.out.println(statusCode);

                if (statusCode >= 200 && statusCode < 300) {
                    String responseBody = response.body().string();
                    String filepath = "./src/main/resources/objects/transaction-" + transactionId + ".json";
                    Path path = Paths.get(filepath);
                    java.nio.file.Files.writeString(path, responseBody);
                    System.out.println("Saved to: " + filepath);
                } else {
                    System.out.println("Error: HTTP " + statusCode);
                    System.out.println(response.body().string());
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void getSharingHistory(Scanner scanner, String serverIP, String serverPort, OkHttpClient client) {
        try {
            System.out.println("Enter Transaction ID:");
            String transactionId = scanner.nextLine();

            System.out.println("Enter Sharer Name:");
            String wrapper = scanner.nextLine();

            String url = "https://" + serverIP + ":" + serverPort + "/api/access/" + transactionId + "?sharedBy=" + wrapper;

            Request request = new Request.Builder()
                    .url(url)
                    .get()
                    .build();

            try (Response response = client.newCall(request).execute()) {
                System.out.println(response.code());
                System.out.println(response.body().string());
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void manageGroups(Scanner scanner, String serverIP, String serverPort, OkHttpClient client) {
             while (true) {

                System.out.println("""
                        Select an option:
                            1 - Create group
                            2 - Delete group
                            3 - Add members to group
                            4 - Remove members from group
                            5 - Grant access to group
                            6 - Revoke access from group
                            7 - Back to main menu
                        """);

                String option = scanner.nextLine();

                switch (option) {
                    case "7" -> {
                        return;
                    }
                    case "1" -> {
                        System.out.println("Insert file path of the json to create group:");
                        String filepath = scanner.nextLine();
                        createGroup(filepath, serverIP, serverPort, client);
                    }
                    case "2" -> {
                        System.out.println("Insert name of the group to delete:");
                        String groupName = scanner.nextLine();
                        deleteGroup(groupName, serverIP, serverPort, client);
                    }
                    case "3" -> {
                        System.out.println("Insert file path of the json to add members to group:");
                        String filepath = scanner.nextLine();
                        addMembersToGroup(filepath, serverIP, serverPort, client);
                    }
                    case "4" -> {
                        removeMembersFromGroup(scanner, serverIP, serverPort, client);
                    }
                    case "5" -> {
                        System.out.println("Insert file path of the json to grant access to group:");
                        String filepath = scanner.nextLine();
                        grantAccessToGroup(filepath, serverIP, serverPort, client);
                    }
                    case "6" -> {
                        revokeAccessFromGroup(scanner, serverIP, serverPort, client);
                    }
                    default -> {
                        System.out.println("Invalid option. Please try again.");
                        continue;
                    }
                }
        }
    }

    private static void createGroup(String filepath, String serverIP, String serverPort, OkHttpClient client) {
        try (FileInputStream fis = new FileInputStream(filepath)) {
            JSONObject jsonObject = new JSONObject(new JSONTokener(fis));   
            String jsonBody = jsonObject.toString();

                String url = "https://" + serverIP + ":" + serverPort + "/api/access/groups";

                Request request = new Request.Builder()
                        .url(url)
                        .post(RequestBody.create(jsonBody, MediaType.get("application/json")))
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    System.out.println(response.code());
                    System.out.println(response.body().string());
                }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void deleteGroup(String groupName, String serverIP, String serverPort, OkHttpClient client) {
        try {
            String url = "https://" + serverIP + ":" + serverPort + "/api/access/groups/" + groupName;

            Request request = new Request.Builder()
                    .url(url)
                    .delete()
                    .build();

            try (Response response = client.newCall(request).execute()) {
                System.out.println(response.code());
                System.out.println(response.body().string());
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void addMembersToGroup(String filepath, String serverIP, String serverPort, OkHttpClient client) {
        try (FileInputStream fis = new FileInputStream(filepath)) {
            JSONObject jsonObject = new JSONObject(new JSONTokener(fis));   
            String jsonBody = jsonObject.toString();

                String url = "https://" + serverIP + ":" + serverPort + "/api/access/groups/" + jsonObject.getString("groupName") + "/members";

                Request request = new Request.Builder()
                        .url(url)
                        .post(RequestBody.create(jsonBody, MediaType.get("application/json")))
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    System.out.println(response.code());
                    System.out.println(response.body().string());
                }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void removeMembersFromGroup(Scanner scanner, String serverIP, String serverPort, OkHttpClient client) {
        try {
            System.out.println("Enter group name:");
            String groupName = scanner.nextLine();
            
            System.out.println("Enter member name:");
            String memberName = scanner.nextLine();

            String url = "https://" + serverIP + ":" + serverPort + "/api/access/groups/" + groupName + "/members/" + memberName;

            Request request = new Request.Builder()
                    .url(url)
                    .delete()
                    .build();

            try (Response response = client.newCall(request).execute()) {
                System.out.println(response.code());
                System.out.println(response.body().string());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void grantAccessToGroup(String filepath, String serverIP, String serverPort, OkHttpClient client) {
        try (FileInputStream fis = new FileInputStream(filepath)) {
            JSONObject jsonObject = new JSONObject(new JSONTokener(fis));   
            String jsonBody = jsonObject.toString();

                String url = "https://" + serverIP + ":" + serverPort + "/api/access/groups/" + jsonObject.getString("groupName") + "/accesses";

                Request request = new Request.Builder()
                        .url(url)
                        .post(RequestBody.create(jsonBody, MediaType.get("application/json")))
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    System.out.println(response.code());
                    System.out.println(response.body().string());
                }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void revokeAccessFromGroup(Scanner scanner, String serverIP, String serverPort, OkHttpClient client) {
        try {
            System.out.println("Enter group name:");
            String groupName = scanner.nextLine();
            
            System.out.println("Enter transaction ID:");
            String txId = scanner.nextLine();

            String url = "https://" + serverIP + ":" + serverPort + "/api/access/groups/" + groupName + "/accesses/" + txId;

            Request request = new Request.Builder()
                    .url(url)
                    .delete()
                    .build();

            try (Response response = client.newCall(request).execute()) {
                System.out.println(response.code());
                System.out.println(response.body().string());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

}