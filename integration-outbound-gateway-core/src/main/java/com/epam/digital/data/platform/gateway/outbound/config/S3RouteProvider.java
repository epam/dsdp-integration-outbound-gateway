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
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.event.EventListener;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * {@link RouteProvider} that reads the {@code .yaml} routes under the registries/ and services/
 * prefixes of an S3-compatible bucket into memory once, at {@link ApplicationStartedEvent} --
 * before {@code RouteStartupLoader} registers them at {@code ApplicationReadyEvent}.
 *
 * <p>The bucket is filled from the regulations' {@code camel-configs} directory by the
 * {@code process-camel-configs} Tekton task, which then restarts the deployment so that changed
 * routes are picked up.
 *
 * <p>A prefix that cannot be listed, or an object that cannot be read, is logged with its stack
 * trace and skipped: the routes that did load are still served.
 */
@Slf4j
@RequiredArgsConstructor
public class S3RouteProvider implements RouteProvider {

  private final RouteStorageProperties props;
  private final S3Client s3Client;

  private final Map<String, String> registryRoutes = new LinkedHashMap<>();
  private final Map<String, String> serviceRoutes = new LinkedHashMap<>();

  @Override
  public Map<String, String> getRegistryRoutes() {
    return Collections.unmodifiableMap(registryRoutes);
  }

  @Override
  public Map<String, String> getServiceRoutes() {
    return Collections.unmodifiableMap(serviceRoutes);
  }

  @EventListener(ApplicationStartedEvent.class)
  public void loadRoutes() {
    log.info("Loading routes from bucket '{}' at endpoint '{}'",
        props.getBucket(), props.getEndpoint());
    loadPrefix(props.getRegistriesPrefix(), registryRoutes);
    loadPrefix(props.getServicesPrefix(), serviceRoutes);
    log.info("Loaded {} registry and {} service route(s) from S3 storage",
        registryRoutes.size(), serviceRoutes.size());
  }

  private void loadPrefix(String prefix, Map<String, String> target) {
    try {
      String continuationToken = null;
      do {
        ListObjectsV2Response page = s3Client.listObjectsV2(ListObjectsV2Request.builder()
            .bucket(props.getBucket())
            .prefix(prefix)
            .continuationToken(continuationToken)
            .build());
        page.contents().forEach(object -> loadObject(object, target));
        continuationToken = Boolean.TRUE.equals(page.isTruncated())
            ? page.nextContinuationToken() : null;
      } while (continuationToken != null);
    } catch (Exception e) {
      log.error("Failed to list routes under prefix '{}' of bucket '{}' -- no routes loaded "
          + "from it", prefix, props.getBucket(), e);
    }
  }

  private void loadObject(S3Object object, Map<String, String> target) {
    String key = object.key();
    if (key.endsWith("/") || !key.endsWith(".yaml")) {
      return;
    }
    GetObjectRequest request = GetObjectRequest.builder()
        .bucket(props.getBucket())
        .key(key)
        .build();
    try (InputStream content = s3Client.getObject(request)) {
      target.put(key.substring(key.lastIndexOf('/') + 1),
          new String(content.readAllBytes(), StandardCharsets.UTF_8));
      log.debug("Read route: {}", key);
    } catch (IOException | RuntimeException e) {
      log.error("Failed to read route '{}' from bucket '{}' -- skipping it",
          key, props.getBucket(), e);
    }
  }
}
