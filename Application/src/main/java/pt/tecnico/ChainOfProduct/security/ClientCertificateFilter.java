package pt.tecnico.ChainOfProduct.security;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.logging.Logger;

@Component
public class ClientCertificateFilter implements Filter {
    
    private static final Logger logger = Logger.getLogger(ClientCertificateFilter.class.getName());
    
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        X509Certificate[] certs = (X509Certificate[]) httpRequest.getAttribute("jakarta.servlet.request.X509Certificate");
        
        if (certs != null && certs.length > 0) {
            X509Certificate clientCert = certs[0];
            
            // Extract client identity from certificate
            String clientDN = clientCert.getSubjectX500Principal().getName();
            String clientCN = extractCN(clientDN);
            
            // Extract public key from certificate
            String publicKey = Base64.getEncoder().encodeToString(
                clientCert.getPublicKey().getEncoded()
            );
            
            // Store client information in request attributes for use in controllers
            httpRequest.setAttribute("clientIdentity", clientCN);
            httpRequest.setAttribute("clientPublicKey", publicKey);
            httpRequest.setAttribute("clientCertificate", clientCert);
            
            logger.info("Client authenticated via mTLS - CN: " + clientCN);
        } else {
            logger.warning("No client certificate provided in request");
        }
        
        chain.doFilter(request, response);
    }
    
    /**
     * Extract Common Name (CN) from Distinguished Name (DN)
     * Example DN: "CN=client1,OU=SIRS,O=Tecnico,L=Lisbon,ST=Lisbon,C=PT"
     */
    private String extractCN(String dn) {
        String[] parts = dn.split(",");
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.startsWith("CN=")) {
                return trimmed.substring(3);
            }
        }
        return dn; // Return full DN if CN not found
    }
}
