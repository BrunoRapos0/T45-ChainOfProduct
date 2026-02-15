# Add this dependency to Application/pom.xml on your VM

Add the following dependency to the `<dependencies>` section of your `/home/kali/Desktop/app/Application/pom.xml` file:

```xml
<!-- Apache HttpClient 5 for SSL/TLS support in RestTemplate -->
<dependency>
    <groupId>org.apache.httpcomponents.client5</groupId>
    <artifactId>httpclient5</artifactId>
</dependency>
```

## Complete dependency section should include:

```xml
<dependencies>
    <!-- Your existing dependencies -->
    
    <!-- Apache HttpClient 5 for mutual TLS with Group Server -->
    <dependency>
        <groupId>org.apache.httpcomponents.client5</groupId>
        <artifactId>httpclient5</artifactId>
    </dependency>
    
    <!-- Continue with other dependencies -->
</dependencies>
```

## After adding the dependency:

1. Save the pom.xml file
2. Run: `mvn clean compile`
3. Then: `mvn spring-boot:run`

This will download the Apache HttpClient 5 libraries needed for the GroupServerSSLConfig class to compile successfully.
