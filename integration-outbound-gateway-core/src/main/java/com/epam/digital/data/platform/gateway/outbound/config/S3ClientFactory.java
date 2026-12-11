/*
 * Copyright 2026 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package com.epam.digital.data.platform.gateway.outbound.config;

import java.net.URI;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.conn.ssl.NoopHostnameVerifier;
import org.apache.http.conn.ssl.SSLConnectionSocketFactory;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.lang.Nullable;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

/** Builds the {@link S3Client} used to read routes from any S3-compatible store. */
@Slf4j
final class S3ClientFactory {

  static final String SSL_BUNDLE_NAME = "route-storage";

  private S3ClientFactory() {
  }

  static S3Client create(RouteStorageProperties props, @Nullable SslBundles sslBundles) {
    ApacheHttpClient.Builder httpClient = ApacheHttpClient.builder();
    if ("HTTPS".equalsIgnoreCase(props.getProtocol())) {
      if (sslBundles == null) {
        throw new IllegalStateException(
            "gateway.route-storage.protocol=HTTPS needs the '" + SSL_BUNDLE_NAME + "' SSL bundle");
      }
      httpClient.socketFactory(new SSLConnectionSocketFactory(
          sslBundles.getBundle(SSL_BUNDLE_NAME).createSslContext(),
          NoopHostnameVerifier.INSTANCE));
      log.info("S3 route storage TLS configured from the '{}' SSL bundle", SSL_BUNDLE_NAME);
    }
    return S3Client.builder()
        .endpointOverride(URI.create(props.getEndpoint()))
        .region(Region.of(props.getRegion()))
        .credentialsProvider(StaticCredentialsProvider.create(
            AwsBasicCredentials.create(props.getAccessKey(), props.getSecretKey())))
        .serviceConfiguration(S3Configuration.builder()
            .pathStyleAccessEnabled(props.isPathStyleAccessEnabled())
            .build())
        .httpClientBuilder(httpClient)
        .build();
  }
}
