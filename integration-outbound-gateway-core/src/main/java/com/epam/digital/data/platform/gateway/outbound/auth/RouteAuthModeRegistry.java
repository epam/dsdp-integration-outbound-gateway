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

package com.epam.digital.data.platform.gateway.outbound.auth;

import com.epam.digital.data.platform.gateway.outbound.dto.RouteAuthMode;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Indexes each route's declared {@code authMode} at load time, keyed by the route id (the
 * same {@code direct:}/{@code platform-http:} endpoint name it's addressed by at lookup
 * time) -- modeled directly on {@code RouteCacheKeysRegistry}'s existing convention for
 * {@code cacheKeys}, not invented from scratch.
 *
 * <p>PoC note: a real implementation parses the loaded YAML's {@code setProperty} steps the
 * same way {@code RouteCacheKeysRegistry} does; this class exposes the same {@code
 * index(name, yaml)}/{@code lookup(routeId)} contract against a regex extraction so the
 * mechanism is demonstrable without porting the full YAML-DSL parser.
 */
@Component
public class RouteAuthModeRegistry {

  private static final Pattern ROUTE_ID_PATTERN = Pattern.compile("id:\\s*\"?([\\w-]+)\"?");
  private static final Pattern AUTH_MODE_PATTERN =
      Pattern.compile("name:\\s*\"authMode\"\\s*,\\s*constant:\\s*\"([\\w-]+)\"");

  private final Map<String, RouteAuthMode> authModeByRouteId = new ConcurrentHashMap<>();

  public void index(String yaml) {
    Matcher idMatcher = ROUTE_ID_PATTERN.matcher(yaml);
    if (!idMatcher.find()) {
      return;
    }
    String routeId = idMatcher.group(1);

    Matcher authMatcher = AUTH_MODE_PATTERN.matcher(yaml);
    RouteAuthMode mode = authMatcher.find()
        ? RouteAuthMode.valueOf(authMatcher.group(1).toUpperCase(Locale.ROOT).replace('-', '_'))
        : RouteAuthMode.SYSTEM;

    authModeByRouteId.put(routeId, mode);
  }

  public RouteAuthMode lookup(String routeId) {
    return authModeByRouteId.getOrDefault(routeId, RouteAuthMode.SYSTEM);
  }
}
