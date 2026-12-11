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
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.event.EventListener;

/**
 * OSS default {@link RouteProvider}: loads {@code .yaml} route definitions from configured
 * filesystem paths into memory, once, at {@link ApplicationStartedEvent}.
 *
 * <p>Routes are read from {@code gateway.registry.path}/{@code gateway.services.path}
 * (defaults {@code /app/registries}/{@code /app/services}). The provider reads mounted files at startup.
 * Restart the pods or trigger a rollout to load updated routes without rebuilding the image.
 *
 * <p>{@code @ConditionalOnMissingBean} so a country supplying its own {@link RouteProvider}
 * (e.g. an S3-backed one) overrides this cleanly.
 */
@Slf4j
public class FileSystemRouteProvider implements RouteProvider {

  @Value("${gateway.registry.path:/app/registries}")
  private String registryPath;

  @Value("${gateway.services.path:/app/services}")
  private String servicesPath;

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
    log.info("Loading routes from filesystem: registries='{}', services='{}'", registryPath, servicesPath);
    loadDirectory(resolveDirectory(registryPath), registryRoutes);
    loadDirectory(resolveDirectory(servicesPath), serviceRoutes);
    log.info("Loaded {} registry and {} service route(s) from filesystem",
        registryRoutes.size(), serviceRoutes.size());
  }

  /**
   * Normalizes the configured path before use -- these are operator-supplied deployment
   * paths (a {@code @Value}-bound property, never end-user input), but normalizing first
   * neutralizes any {@code ..} traversal the path might contain regardless of source.
   */
  private File resolveDirectory(String path) {
    return Paths.get(path).normalize().toFile();
  }

  private void loadDirectory(File dir, Map<String, String> target) {
    if (!dir.exists() || !dir.isDirectory()) {
      log.warn("Route directory not found, skipping: {}", dir.getAbsolutePath());
      return;
    }
    File[] files = dir.listFiles((d, name) -> name.endsWith(".yaml"));
    if (files == null) {
      return;
    }
    for (File file : files) {
      try {
        target.put(file.getName(), Files.readString(file.toPath()));
      } catch (IOException e) {
        throw new IllegalStateException("Failed to read route: " + file.getName(), e);
      }
    }
  }
}
