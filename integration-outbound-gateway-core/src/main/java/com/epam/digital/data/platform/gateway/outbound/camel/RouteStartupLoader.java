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

package com.epam.digital.data.platform.gateway.outbound.camel;

import com.epam.digital.data.platform.gateway.outbound.auth.RouteAuthModeRegistry;
import com.epam.digital.data.platform.gateway.outbound.spi.RouteProvider;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.CamelContext;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.dsl.yaml.YamlRoutesBuilderLoader;
import org.apache.camel.model.Model;
import org.apache.camel.model.RouteDefinition;
import org.apache.camel.spi.Resource;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Registers Camel YAML routes from the injected {@link RouteProvider} into the Camel
 * context at startup:
 * {@code YamlRoutesBuilderLoader} + {@code camelContext.addRoutes(...)} against in-memory
 * YAML content, provider-agnostic (filesystem, S3, or a mounted ConfigMap all look the same
 * from here).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RouteStartupLoader {

  private final CamelContext camelContext;
  private final RouteProvider routeProvider;
  private final RouteAuthModeRegistry authModeRegistry;

  @EventListener(ApplicationReadyEvent.class)
  public void loadAll() {
    Map<String, String> registryRoutes = routeProvider.getRegistryRoutes();
    Map<String, String> serviceRoutes = routeProvider.getServiceRoutes();
    List<String> failed = new ArrayList<>();
    registryRoutes.forEach((name, yaml) -> loadRoute(name, yaml, failed));
    serviceRoutes.forEach((name, yaml) -> loadRoute(name, yaml, failed));
    if (failed.isEmpty()) {
      log.info("Loaded {} registry and {} service route(s)",
          registryRoutes.size(), serviceRoutes.size());
    } else {
      log.error("Loaded {} of {} route(s); {} failed to initialize and are NOT available: {}",
          registryRoutes.size() + serviceRoutes.size() - failed.size(),
          registryRoutes.size() + serviceRoutes.size(), failed.size(), failed);
    }
  }

  /**
   * A route that cannot be initialized must not take the whole application down: it is logged
   * with its stack trace, anything it had already registered is discarded, and loading carries
   * on with the remaining routes.
   */
  private void loadRoute(String name, String yaml, List<String> failed) {
    Set<String> definitionIdsBefore = routeDefinitionIds();
    try {
      loadRouteFromString(name, yaml);
    } catch (Exception e) {
      log.error("Failed to initialize route '{}' -- skipping it, the application keeps running "
          + "without it", name, e);
      discardRoutesAddedSince(definitionIdsBefore);
      failed.add(name);
    }
  }

  private void loadRouteFromString(String name, String yaml) throws Exception {
    try (YamlRoutesBuilderLoader loader = new YamlRoutesBuilderLoader()) {
      loader.setCamelContext(camelContext);
      loader.start();
      Resource resource = createInMemoryResource(name, yaml);
      RouteBuilder builder = (RouteBuilder) loader.loadRoutesBuilder(resource);
      camelContext.addRoutes(builder);
      authModeRegistry.index(yaml);
      log.info("Loaded route: {}", name);
    }
  }

  private Set<String> routeDefinitionIds() {
    Set<String> ids = new HashSet<>();
    model().getRouteDefinitions().forEach(definition -> ids.add(definition.getRouteId()));
    return ids;
  }

  private void discardRoutesAddedSince(Set<String> definitionIdsBefore) {
    for (RouteDefinition definition : List.copyOf(model().getRouteDefinitions())) {
      String routeId = definition.getRouteId();
      if (definitionIdsBefore.contains(routeId)) {
        continue;
      }
      try {
        if (camelContext.getRoute(routeId) != null) {
          camelContext.getRouteController().stopRoute(routeId);
          camelContext.removeRoute(routeId);
        }
        model().removeRouteDefinition(definition);
      } catch (Exception e) {
        log.warn("Could not discard partially loaded route '{}'", routeId, e);
      }
    }
  }

  private Model model() {
    return camelContext.getCamelContextExtension().getContextPlugin(Model.class);
  }

  private Resource createInMemoryResource(String name, String content) {
    byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
    return new Resource() {
      @Override
      public String getScheme() {
        return "mem";
      }

      @Override
      public String getLocation() {
        return "mem:" + name;
      }

      @Override
      public boolean exists() {
        return true;
      }

      @Override
      public InputStream getInputStream() {
        return new ByteArrayInputStream(bytes);
      }
    };
  }
}
