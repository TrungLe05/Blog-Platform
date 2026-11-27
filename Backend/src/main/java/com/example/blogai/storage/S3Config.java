package com.example.blogai.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.net.URI;

@Configuration
public class S3Config {

    /**
     * Credentials are resolved lazily from the default AWS chain (env vars, profile, instance role),
     * so the context starts without them (CI, tests) and only an actual upload needs them.
     */
    @Bean(destroyMethod = "close")
    public S3Client s3Client(@Value("${storage.s3.region}") String region,
                             @Value("${storage.s3.endpoint:}") String endpoint) {
        var builder = S3Client.builder()
                .region(Region.of(region))
                .credentialsProvider(DefaultCredentialsProvider.builder().build());
        if (!endpoint.isBlank()) {
            // MinIO / LocalStack serve buckets as a path, not a subdomain
            builder.endpointOverride(URI.create(endpoint)).forcePathStyle(true);
        }
        return builder.build();
    }
}
