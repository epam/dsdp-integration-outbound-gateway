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

package com.epam.digital.data.platform.gateway.outbound.autoconfigure;

import com.epam.digital.data.platform.gateway.outbound.auth.RetainAccessTokenPolicy;
import com.epam.digital.data.platform.gateway.outbound.config.DefaultApplicantClaimsResolver;
import com.epam.digital.data.platform.gateway.outbound.config.FileSystemRouteProvider;
import com.epam.digital.data.platform.gateway.outbound.context.ExternalContextRepository;
import com.epam.digital.data.platform.gateway.outbound.context.MongoExternalContextStore;
import com.epam.digital.data.platform.gateway.outbound.spi.AccessTokenRetentionPolicy;
import com.epam.digital.data.platform.gateway.outbound.spi.ApplicantClaimsResolver;
import com.epam.digital.data.platform.gateway.outbound.spi.ExternalContextStore;
import com.epam.digital.data.platform.gateway.outbound.spi.RouteProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;

/**
 * Component-scans this module's package so a consuming app (a service bus gateway, or this
 * module's own {@code -app}) picks up every bean here without listing them individually.
 *
 * <p>Hard constraint: the consuming app's
 * own main-class package must be a parent of, or share a common ancestor discoverable by,
 * Spring Boot's component scan with this package -- otherwise route registration silently
 * stops with no boot error.
 */
@AutoConfiguration
@ComponentScan(basePackages = "com.epam.digital.data.platform.gateway.outbound")
@org.springframework.data.mongodb.repository.config.EnableMongoRepositories(
    basePackages = "com.epam.digital.data.platform.gateway.outbound.context")
public class IntegrationOutboundGatewayAutoConfiguration {

  // @ConditionalOnMissingBean has to sit on these @Bean methods: on a scanned @Component it
  // matches the class's own bean definition and the default would never be created.

  @Bean
  @ConditionalOnMissingBean(ApplicantClaimsResolver.class)
  public DefaultApplicantClaimsResolver defaultApplicantClaimsResolver() {
    return new DefaultApplicantClaimsResolver();
  }

  @Bean
  @ConditionalOnMissingBean(RouteProvider.class)
  public FileSystemRouteProvider fileSystemRouteProvider() {
    return new FileSystemRouteProvider();
  }

  @Bean
  @ConditionalOnMissingBean(AccessTokenRetentionPolicy.class)
  public RetainAccessTokenPolicy retainAccessTokenPolicy() {
    return new RetainAccessTokenPolicy();
  }

  @Bean
  @ConditionalOnMissingBean(ExternalContextStore.class)
  public MongoExternalContextStore mongoExternalContextStore(
      ExternalContextRepository repository) {
    return new MongoExternalContextStore(repository);
  }
}
