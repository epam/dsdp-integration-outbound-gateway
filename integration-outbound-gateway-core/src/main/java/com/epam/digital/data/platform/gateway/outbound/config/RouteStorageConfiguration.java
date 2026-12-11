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

import com.epam.digital.data.platform.gateway.outbound.spi.RouteProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Switches route loading to S3 when {@code gateway.route-storage.endpoint} is set. The
 * {@code @ConditionalOnMissingBean} is on the {@code @Bean} method, not on a scanned class (see
 * {@code IntegrationOutboundGatewayAutoConfiguration}); this configuration is registered before
 * the filesystem default, which therefore backs off, while an installation's own {@link
 * RouteProvider} still wins over both.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty("gateway.route-storage.endpoint")
@EnableConfigurationProperties(RouteStorageProperties.class)
public class RouteStorageConfiguration {

  @Bean
  public S3Client routeStorageS3Client(
      RouteStorageProperties props, ObjectProvider<SslBundles> sslBundles) {
    return S3ClientFactory.create(props, sslBundles.getIfAvailable());
  }

  @Bean
  @ConditionalOnMissingBean(RouteProvider.class)
  public S3RouteProvider s3RouteProvider(RouteStorageProperties props, S3Client routeStorageS3Client) {
    return new S3RouteProvider(props, routeStorageS3Client);
  }
}
