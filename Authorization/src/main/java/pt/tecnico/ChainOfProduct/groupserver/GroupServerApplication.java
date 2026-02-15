package pt.tecnico.ChainOfProduct;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Group Management Server
 * 
 * SECURITY MODEL:
 * - Pure policy oracle: "who is currently in group X?"
 * - Transaction Server is responsible for:
 *   1. Authorization (verify requester is seller/buyer)
 *   2. Key wrapping (per-member encryption)
 *   3. Audit (create Access records)
 * 
 * @see pt.tecnico.ChainOfProduct.groupserver.controller.GroupController
 */
@SpringBootApplication
public class GroupServerApplication {
    
    public static void main(String[] args) {
        // Load environment variables from .env file if present
        Dotenv dotenv = Dotenv.configure()
            .ignoreIfMissing()
            .load();
        
        // Set system properties from environment
        dotenv.entries().forEach(entry -> 
            System.setProperty(entry.getKey(), entry.getValue())
        );
        
        SpringApplication.run(GroupServerApplication.class, args);
    }
}
