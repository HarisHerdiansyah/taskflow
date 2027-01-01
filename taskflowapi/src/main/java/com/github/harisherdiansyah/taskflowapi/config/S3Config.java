package com.github.harisherdiansyah.taskflowapi.config;

import java.net.URI;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@ConditionalOnProperty(
  prefix = "app.storage.r2",
  name = "enabled",
  havingValue = "true"
)
public class S3Config {

  @Bean
  S3Client s3Client(
    @Value("${app.storage.r2.account-id}") String accountId,
    @Value("${app.storage.r2.endpoint:}") String endpoint,
    @Value("${app.storage.r2.region:auto}") String region,
    @Value("${app.storage.r2.access-key-id}") String accessKeyId,
    @Value("${app.storage.r2.secret-access-key}") String secretAccessKey
  ) {
    return S3Client.builder()
      .endpointOverride(resolveEndpoint(accountId, endpoint))
      .region(Region.of(region))
      .credentialsProvider(credentialsProvider(accessKeyId, secretAccessKey))
      .serviceConfiguration(
        S3Configuration.builder()
          .pathStyleAccessEnabled(true)
          .build()
      )
      .build();
  }

  @Bean
  S3Presigner s3Presigner(
    @Value("${app.storage.r2.account-id}") String accountId,
    @Value("${app.storage.r2.endpoint:}") String endpoint,
    @Value("${app.storage.r2.region:auto}") String region,
    @Value("${app.storage.r2.access-key-id}") String accessKeyId,
    @Value("${app.storage.r2.secret-access-key}") String secretAccessKey
  ) {
    return S3Presigner.builder()
      .endpointOverride(resolveEndpoint(accountId, endpoint))
      .region(Region.of(region))
      .credentialsProvider(credentialsProvider(accessKeyId, secretAccessKey))
      .serviceConfiguration(
        S3Configuration.builder()
          .pathStyleAccessEnabled(true)
          .build()
      )
      .build();
  }

  private URI resolveEndpoint(String accountId, String endpoint) {
    String trimmedEndpoint = endpoint == null ? "" : endpoint.trim();
    String trimmedAccountId = accountId == null ? "" : accountId.trim();
    if (trimmedEndpoint.isEmpty() && trimmedAccountId.isEmpty()) {
      throw new IllegalStateException(
        "R2 endpoint or account ID must be configured when R2 is enabled."
      );
    }

    String resolvedEndpoint = trimmedEndpoint.isEmpty()
      ? "https://" + trimmedAccountId + ".r2.cloudflarestorage.com"
      : trimmedEndpoint;
    return URI.create(resolvedEndpoint);
  }

  private StaticCredentialsProvider credentialsProvider(
    String accessKeyId,
    String secretAccessKey
  ) {
    if (accessKeyId.isBlank() || secretAccessKey.isBlank()) {
      throw new IllegalStateException(
        "R2 access key ID and secret access key must be configured when R2 is enabled."
      );
    }

    return StaticCredentialsProvider.create(
      AwsBasicCredentials.create(accessKeyId, secretAccessKey)
    );
  }
}
