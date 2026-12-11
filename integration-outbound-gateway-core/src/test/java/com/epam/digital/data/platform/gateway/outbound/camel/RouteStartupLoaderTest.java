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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.gateway.outbound.auth.RouteAuthModeRegistry;
import com.epam.digital.data.platform.gateway.outbound.spi.RouteProvider;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.camel.CamelContext;
import org.apache.camel.impl.DefaultCamelContext;
import org.apache.camel.model.ModelCamelContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RouteStartupLoaderTest {

  private static final String VALID_ROUTE_YAML = """
      - route:
          id: "demo-route"
          from:
            uri: "direct:demo-route"
            steps:
              - log:
                  message: "hello"
      """;

  private final CamelContext camelContext = new DefaultCamelContext();
  private final RouteProvider routeProvider = mock(RouteProvider.class);
  private final RouteAuthModeRegistry authModeRegistry = mock(RouteAuthModeRegistry.class);
  private final RouteStartupLoader loader =
      new RouteStartupLoader(camelContext, routeProvider, authModeRegistry);

  @AfterEach
  void tearDown() {
    camelContext.stop();
  }

  @Test
  void loadsRegistryAndServiceRoutesAndIndexesAuthMode() {
    when(routeProvider.getRegistryRoutes()).thenReturn(Map.of("demo-route.yaml", VALID_ROUTE_YAML));
    when(routeProvider.getServiceRoutes()).thenReturn(Map.of());

    loader.loadAll();

    assertThat(((ModelCamelContext) camelContext).getRouteDefinitions()).hasSize(1);
    verify(authModeRegistry).index(VALID_ROUTE_YAML);
  }

  private static final String ROUTE_WITH_UNKNOWN_ENDPOINT = """
      - route:
          id: "unknown-endpoint-route"
          from:
            uri: "direct:unknown-endpoint"
            steps:
              - to:
                  uri: "no-such-component:whatever"
      """;

  private static final String FILE_WITH_GOOD_AND_BAD_ROUTE = """
      - route:
          id: "good-sibling"
          from:
            uri: "direct:good-sibling"
            steps:
              - log:
                  message: "ok"
      - route:
          id: "bad-sibling"
          from:
            uri: "direct:bad-sibling"
            steps:
              - to:
                  uri: "no-such-component:whatever"
      """;

  @Test
  void skipsRoutesThatFailToInitializeAndStillLoadsTheRest() throws Exception {
    camelContext.start();
    Map<String, String> registry = new LinkedHashMap<>();
    registry.put("bad-yaml.yaml", "not valid camel route yaml: [[");
    registry.put("demo-route.yaml", VALID_ROUTE_YAML);
    registry.put("unknown-endpoint.yaml", ROUTE_WITH_UNKNOWN_ENDPOINT);
    when(routeProvider.getRegistryRoutes()).thenReturn(registry);
    when(routeProvider.getServiceRoutes()).thenReturn(Map.of());

    assertThatCode(loader::loadAll).doesNotThrowAnyException();

    assertThat(((ModelCamelContext) camelContext).getRouteDefinitions().stream()
        .map(r -> r.getRouteId()).toList()).containsExactly("demo-route");
    assertThat(camelContext.getRoute("demo-route")).isNotNull();
    assertThat(camelContext.getRoute("unknown-endpoint-route")).isNull();
    verify(authModeRegistry).index(VALID_ROUTE_YAML);
    verify(authModeRegistry, never()).index(ROUTE_WITH_UNKNOWN_ENDPOINT);
  }

  @Test
  void discardsRoutesOfAFileThatOnlyPartiallyLoaded() throws Exception {
    camelContext.start();
    when(routeProvider.getRegistryRoutes()).thenReturn(Map.of("demo-route.yaml", VALID_ROUTE_YAML));
    when(routeProvider.getServiceRoutes()).thenReturn(Map.of("mixed.yaml", FILE_WITH_GOOD_AND_BAD_ROUTE));

    loader.loadAll();

    assertThat(camelContext.getRoute("good-sibling")).isNull();
    assertThat(camelContext.getRoute("bad-sibling")).isNull();
    assertThat(((ModelCamelContext) camelContext).getRouteDefinitions().stream()
        .map(r -> r.getRouteId()).toList()).containsExactly("demo-route");
  }

  @Test
  void startsWithNoRoutesWhenEveryRouteFails() throws Exception {
    camelContext.start();
    when(routeProvider.getRegistryRoutes()).thenReturn(Map.of());
    when(routeProvider.getServiceRoutes()).thenReturn(Map.of("bad.yaml", "not valid camel route yaml: [["));

    assertThatCode(loader::loadAll).doesNotThrowAnyException();

    assertThat(((ModelCamelContext) camelContext).getRouteDefinitions()).isEmpty();
    assertThat(camelContext.getRoutes()).isEmpty();
  }
}
