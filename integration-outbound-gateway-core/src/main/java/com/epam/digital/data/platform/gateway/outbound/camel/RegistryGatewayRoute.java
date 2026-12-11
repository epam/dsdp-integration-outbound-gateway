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
import com.epam.digital.data.platform.gateway.outbound.dto.ApplicantClaims;
import com.epam.digital.data.platform.gateway.outbound.dto.RouteAuthMode;
import com.epam.digital.data.platform.gateway.outbound.model.CustomHttpHeaders;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The single shared dynamic entrypoint for registry routes: {@code
 * platform-http:/api/outbound-gateway/{routeName}}, GET only -- dispatches to {@code
 * direct:${header.routeName}}.
 *
 * <p>The header-setting step is the one genuinely new piece vs. today's code: it now
 * consults {@link RouteAuthModeRegistry} and only falls back to the fixed
 * {@code X-Bridge-Authorization} system credential for {@code authMode: system} (every
 * route, by default, unchanged) -- a {@code citizen-passthrough} route instead forwards the
 * retained {@code jwt.accessToken} variable.
 */
@Component
@RequiredArgsConstructor
public class RegistryGatewayRoute extends RouteBuilder {

  private final ApplicantContextResolver contextResolver;
  private final RouteAuthModeRegistry authModeRegistry;

  // Property keys match the deployed configuration; renaming them requires a values migration.
  @Value("${digital-bridge.credentials.token}")
  private String bridgeToken;

  @Value("${digital-bridge.proxy.base-url}")
  private String baseUrl;

  @Override
  public void configure() {
    from("platform-http:/api/outbound-gateway/{routeName}?httpMethodRestrict=GET")
        .routeId("registry-gateway")
        .process(this::buildContextAndAuthenticate)
        .toD("direct:${header.routeName}");
  }

  void buildContextAndAuthenticate(Exchange exchange) {
    ApplicantClaims claims = contextResolver.resolve(exchange);

    // extraClaims first so baseUrl/keycloakId always win -- no installation-specific claim
    // (voen/pin/documentNumber/etc.) is allowed to shadow the two fixed ctx entries.
    Map<String, Object> ctx = new HashMap<>(claims.getExtraClaims());
    ctx.put("baseUrl", baseUrl);
    ctx.put("keycloakId", claims.getKeycloakId());
    exchange.setVariable("ctx", ctx);

    String routeName = exchange.getIn().getHeader("routeName", String.class);
    applyAuthHeader(exchange, routeName);
  }

  private void applyAuthHeader(Exchange exchange, String routeName) {
    RouteAuthMode mode = authModeRegistry.lookup(routeName);
    if (mode == RouteAuthMode.SYSTEM) {
      exchange.getIn().setHeader(CustomHttpHeaders.X_BRIDGE_AUTHORIZATION, bridgeToken);
      return;
    }

    Object token = exchange.getVariable("jwt.accessToken");
    if (token != null) {
      exchange.getIn().setHeader(CustomHttpHeaders.X_ACCESS_TOKEN, token.toString());
      return;
    }

    if (mode == RouteAuthMode.CITIZEN_PASSTHROUGH_WITH_FALLBACK) {
      exchange.getIn().setHeader(CustomHttpHeaders.X_BRIDGE_AUTHORIZATION, bridgeToken);
      // a real implementation also emits GatewayAuditFacade.sendAuthPassthroughDegradedToSystem()
      // on this path
    } else {
      throw new SecurityException(
          "Route '" + routeName + "' requires authMode=citizen-passthrough but no token is available");
    }
  }
}
