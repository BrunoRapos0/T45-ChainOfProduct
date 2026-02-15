package pt.tecnico.ChainOfProduct.config;

import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.io.HttpClientConnectionManager;
import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactory;
import org.apache.hc.client5.http.ssl.NoopHostnameVerifier;
import org.apache.hc.core5.ssl.SSLContextBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import javax.net.ssl.SSLContext;
import java.io.InputStream;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.logging.Logger;

/**
 * Configuration for SSL-enabled communication with Group Server.
 * 
 * This sets up mutual TLS (mTLS) where Transaction Server authenticates
 * to Group Server using a client certificate.
 * 
 * SECURITY:
 * - Client certificate proves Transaction Server identity
 * - Group Server verifies certificate against its truststore
 * - Transaction Server verifies Group Server certificate against CA
 */
@Configuration
public class GroupServerSSLConfig {
    
    private static final Logger logger = Logger.getLogger(GroupServerSSLConfig.class.getName());
    
    @Value("${groupserver.ssl.enabled:true}")
    private boolean sslEnabled;
    
    @Value("${groupserver.ssl.client-keystore:classpath:certs/application.p12}")
    private Resource clientKeystore;

    @Value("${groupserver.ssl.client-truststore:classpath:certs/application_truststore.jks}")
    private Resource clientTruststore;
    
    @Value("${groupserver.ssl.client-keystore-password:changeme}")
    private String clientPassword;
    
    @Value("${groupserver.ssl.trust-ca-cert:classpath:certs/ca.pem}")
    private Resource trustedCaCert;
    
    /**
     * Create RestTemplate configured for mutual TLS with Group Server.
     * 
     * If SSL is disabled, returns a standard RestTemplate.
     */
    @Bean(name = "groupServerRestTemplate")
    public RestTemplate groupServerRestTemplate() throws Exception {
        if (!sslEnabled) {
            logger.warning("Group Server SSL is DISABLED. Using plain HTTP (not recommended for production)");
            return new RestTemplate();
        }
        
        logger.info("Configuring SSL-enabled RestTemplate for Group Server communication");
        
        // Load client keystore (our identity - transaction-server certificate)
        KeyStore clientKs = KeyStore.getInstance("PKCS12");
        try (InputStream is = clientKeystore.getInputStream()) {
            clientKs.load(is, clientPassword.toCharArray());
            logger.info("Loaded client keystore for Group Server authentication");
        }
        
        // Load truststore (to verify Group Server's certificate)
        KeyStore trustKs = KeyStore.getInstance("JKS");
        try (InputStream is = clientTruststore.getInputStream()) {
            trustKs.load(is, clientPassword.toCharArray());
            logger.info("Loaded client truststore for Group Server verification");
        }
        
        // Build SSL context with client certificate and CA trust
        SSLContext sslContext = SSLContextBuilder.create()
            .loadKeyMaterial(clientKs, clientPassword.toCharArray())
            .loadTrustMaterial(trustKs, null)
            .build();
        
        // Create HTTP client with SSL and bypass hostname verification
        SSLConnectionSocketFactory sslSocketFactory = new SSLConnectionSocketFactory(
            sslContext,
            NoopHostnameVerifier.INSTANCE  // Bypass SAN hostname verification
        );
        HttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
            .setSSLSocketFactory(sslSocketFactory)
            .build();
        
        HttpClient httpClient = HttpClients.custom()
            .setConnectionManager(connectionManager)
            .build();
        
        HttpComponentsClientHttpRequestFactory requestFactory = new HttpComponentsClientHttpRequestFactory(httpClient);
        
        logger.info("✅ Group Server SSL RestTemplate configured successfully");
        
        return new RestTemplate(requestFactory);
    }
}
