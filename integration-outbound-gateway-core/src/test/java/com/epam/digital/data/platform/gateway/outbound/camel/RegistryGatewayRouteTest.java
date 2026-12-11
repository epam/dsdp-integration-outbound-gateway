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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.gateway.outbound.auth.RouteAuthModeRegistry;
import com.epam.digital.data.platform.gateway.outbound.dto.ApplicantClaims;
import com.epam.digital.data.platform.gateway.outbound.dto.RouteAuthMode;
import com.epam.digital.data.platform.gateway.outbound.model.CustomHttpHeaders;
import org.apache.camel.Exchange;
import org.apache.camel.impl.DefaultCamelContext;
import org.apache.camel.support.DefaultExchange;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class RegistryGatewayRouteTest {

  private final ApplicantContextResolver contextResolver = mock(ApplicantContextResolver.class);
  private final RouteAuthModeRegistry authModeRegistry = mock(RouteAuthModeRegistry.class);
  private RegistryGatewayRoute route;

  @BeforeEach
  void setUp() {
    route = new RegistryGatewayRoute(contextResolver, authModeRegistry);
    ReflectionTestUtils.setField(route, "bridgeToken", "bridge-token");
    ReflectionTestUtils.setField(route, "baseUrl", "https://registry.example");
  }

  @Test
  void configureRegistersTheExpectedRouteDefinition() {
    route.setCamelContext(new DefaultCamelContext());
    route.configure();

    assertThat(route.getRouteCollection().getRoutes()).hasSize(1);
    assertThat(route.getRouteCollection().getRoutes().get(0).getRouteId()).isEqualTo("registry-gateway");
  }

  @Test
  void systemModeAlwaysUsesTheBridgeCredential() {
    Exchange exchange = newExchangeWithRouteName("my-bank-account");
    when(contextResolver.resolve(exchange)).thenReturn(claims());
    when(authModeRegistry.lookup("my-bank-account")).thenReturn(RouteAuthMode.SYSTEM);

    route.buildContextAndAuthenticate(exchange);

    assertThat(exchange.getIn().getHeader(CustomHttpHeaders.X_BRIDGE_AUTHORIZATION)).isEqualTo("bridge-token");
    assertThat(exchange.getIn().getHeader(CustomHttpHeaders.X_ACCESS_TOKEN)).isNull();
    @SuppressWarnings("unchecked")
    var ctx = (java.util.Map<String, Object>) exchange.getVariable("ctx");
    assertThat(ctx).containsEntry("baseUrl", "https://registry.example")
        .containsEntry("keycloakId", "kc-1")
        .containsEntry("voen", "1").containsEntry("pin", "2");
  }

  @Test
  void citizenPassthroughForwardsTheRetainedAccessToken() {
    Exchange exchange = newExchangeWithRouteName("my-data-route");
    exchange.setVariable("jwt.accessToken", "citizen-token");
    when(contextResolver.resolve(exchange)).thenReturn(claims());
    when(authModeRegistry.lookup("my-data-route")).thenReturn(RouteAuthMode.CITIZEN_PASSTHROUGH);

    route.buildContextAndAuthenticate(exchange);

    assertThat(exchange.getIn().getHeader(CustomHttpHeaders.X_ACCESS_TOKEN)).isEqualTo("citizen-token");
    assertThat(exchange.getIn().getHeader(CustomHttpHeaders.X_BRIDGE_AUTHORIZATION)).isNull();
  }

  @Test
  void citizenPassthroughWithoutTokenFallsBackToSystemCredentialWhenFallbackAllowed() {
    Exchange exchange = newExchangeWithRouteName("fallback-route");
    when(contextResolver.resolve(exchange)).thenReturn(claims());
    when(authModeRegistry.lookup("fallback-route"))
        .thenReturn(RouteAuthMode.CITIZEN_PASSTHROUGH_WITH_FALLBACK);

    route.buildContextAndAuthenticate(exchange);

    assertThat(exchange.getIn().getHeader(CustomHttpHeaders.X_BRIDGE_AUTHORIZATION)).isEqualTo("bridge-token");
  }

  @Test
  void citizenPassthroughWithoutTokenAndWithoutFallbackThrows() {
    Exchange exchange = newExchangeWithRouteName("strict-route");
    when(contextResolver.resolve(exchange)).thenReturn(claims());
    when(authModeRegistry.lookup("strict-route")).thenReturn(RouteAuthMode.CITIZEN_PASSTHROUGH);

    assertThatThrownBy(() -> route.buildContextAndAuthenticate(exchange))
        .isInstanceOf(SecurityException.class)
        .hasMessageContaining("strict-route");
  }

  private Exchange newExchangeWithRouteName(String routeName) {
    Exchange exchange = new DefaultExchange(new DefaultCamelContext());
    exchange.getIn().setHeader("routeName", routeName);
    return exchange;
  }

  private ApplicantClaims claims() {
    return ApplicantClaims.builder()
        .keycloakId("kc-1")
        .extraClaims(java.util.Map.of("voen", "1", "pin", "2"))
        .build();
  }
}
