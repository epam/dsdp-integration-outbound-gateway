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

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Connection settings for loading Camel YAML routes from an S3-compatible bucket at startup. */
@ConfigurationProperties(prefix = "gateway.route-storage")
@Data
public class RouteStorageProperties {

  /** S3-compatible endpoint URL. */
  private String endpoint;

  private String accessKey;

  private String secretKey;

  /** Bucket holding the route YAML files. */
  private String bucket;

  private String region = "us-east-1";

  /** Path-style access, required by MinIO and most S3-compatible stores. */
  private boolean pathStyleAccessEnabled = true;

  /** Object key prefix of the registry routes. */
  private String registriesPrefix = "registries/";

  /** Object key prefix of the service routes. */
  private String servicesPrefix = "services/";

  /**
   * {@code HTTP} or {@code HTTPS}. {@code HTTPS} trusts the certificate authority of the Spring
   * Boot SSL bundle named {@code route-storage} (a private CA); anything else uses the JVM's
   * default trust store.
   */
  private String protocol = "HTTP";
}
