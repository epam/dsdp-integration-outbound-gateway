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

import static org.assertj.core.api.Assertions.assertThat;

import com.epam.digital.data.platform.gateway.outbound.spi.RouteProvider;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;

class RouteStorageConfigurationTest {

  private final ApplicationContextRunner runner = new ApplicationContextRunner();

  private static final String[] S3_PROPERTIES = {
      "gateway.route-storage.endpoint=http://localhost:9000",
      "gateway.route-storage.bucket=aws-dev-cluster4-dev-camel-configs",
      "gateway.route-storage.access-key=key",
      "gateway.route-storage.secret-key=secret"};

  @Test
  void withoutAnEndpointNothingS3RelatedIsCreated() {
    runner.withUserConfiguration(RouteStorageConfiguration.class).run(context -> {
      assertThat(context).doesNotHaveBean(S3Client.class);
      assertThat(context).doesNotHaveBean(RouteProvider.class);
    });
  }

  @Test
  void withAnEndpointRoutesAreReadFromS3() {
    runner.withUserConfiguration(RouteStorageConfiguration.class)
        .withPropertyValues(S3_PROPERTIES)
        .run(context -> {
          assertThat(context).hasSingleBean(RouteProvider.class);
          assertThat(context.getBean(RouteProvider.class)).isInstanceOf(S3RouteProvider.class);
          assertThat(context.getBean(RouteStorageProperties.class).getBucket())
              .isEqualTo("aws-dev-cluster4-dev-camel-configs");
        });
  }

  @Test
  void anInstallationsOwnRouteProviderWinsOverS3() {
    runner.withUserConfiguration(CustomRouteProvider.class, RouteStorageConfiguration.class)
        .withPropertyValues(S3_PROPERTIES)
        .run(context -> {
          assertThat(context).hasSingleBean(RouteProvider.class);
          assertThat(context.getBean(RouteProvider.class)).isNotInstanceOf(S3RouteProvider.class);
        });
  }

  @Configuration(proxyBeanMethods = false)
  static class CustomRouteProvider {

    @Bean
    RouteProvider customRouteProvider() {
      return new RouteProvider() {
        @Override
        public Map<String, String> getRegistryRoutes() {
          return Map.of();
        }

        @Override
        public Map<String, String> getServiceRoutes() {
          return Map.of();
        }
      };
    }
  }
}
