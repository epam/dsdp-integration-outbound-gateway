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

import static org.assertj.core.api.Assertions.assertThat;

import com.epam.digital.data.platform.gateway.outbound.dto.RouteAuthMode;
import org.junit.jupiter.api.Test;

class RouteAuthModeRegistryTest {

  // RouteAuthModeRegistry's index() matches two independent regexes against the raw route
  // definition text -- id: "..." for the route id, and the exact
  // name: "authMode", constant: "..." shape for the auth-mode step. These fixtures match
  // those regexes directly; they are not meant to be parsed as real Camel YAML elsewhere.

  @Test
  void indexesDeclaredAuthModePerRouteId() {
    RouteAuthModeRegistry registry = new RouteAuthModeRegistry();

    registry.index("id: \"my-route\"\nname: \"authMode\", constant: \"citizen-passthrough\"");

    assertThat(registry.lookup("my-route")).isEqualTo(RouteAuthMode.CITIZEN_PASSTHROUGH);
  }

  @Test
  void defaultsToSystemWhenAuthModeStepIsAbsent() {
    RouteAuthModeRegistry registry = new RouteAuthModeRegistry();

    registry.index("id: \"another-route\"\nfrom: \"direct:another-route\"");

    assertThat(registry.lookup("another-route")).isEqualTo(RouteAuthMode.SYSTEM);
  }

  @Test
  void resolvesHyphenatedModeNameToEnumConstant() {
    RouteAuthModeRegistry registry = new RouteAuthModeRegistry();

    registry.index(
        "id: \"fallback-route\"\nname: \"authMode\", constant: \"citizen-passthrough-with-fallback\"");

    assertThat(registry.lookup("fallback-route"))
        .isEqualTo(RouteAuthMode.CITIZEN_PASSTHROUGH_WITH_FALLBACK);
  }

  @Test
  void lookupDefaultsToSystemForUnknownRouteId() {
    RouteAuthModeRegistry registry = new RouteAuthModeRegistry();

    assertThat(registry.lookup("never-indexed")).isEqualTo(RouteAuthMode.SYSTEM);
  }

  @Test
  void ignoresTextWithNoRouteId() {
    RouteAuthModeRegistry registry = new RouteAuthModeRegistry();

    registry.index("from: \"direct:no-id\"");

    assertThat(registry.lookup("no-id")).isEqualTo(RouteAuthMode.SYSTEM);
  }
}
