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

package com.epam.digital.data.platform.gateway.outbound.client;

import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * HTTP client for {@code integration-outbound-gateway}'s remote-invoke surface ({@code
 * POST /api/outbound-gateway/invoke/{routeName}}, see {@code RemoteInvokeRoute} in
 * {@code -core}). This is the mechanism {@code integration-inbound-gateway-core}'s default
 * {@code RemoteOutboundRouteInvoker} uses to reach a separately-deployed outbound gateway --
 * i.e. the actual cross-process path both canonical installations use, not an edge case.
 *
 * <p>{@code url} resolves against the same {@code outbound-gateway.base-url} property the
 * old hand-rolled client read -- a Feign-only change, no values.yaml/Vault-secret-path churn
 * for consumers. A consumer enables this client with {@code @EnableFeignClients(clients =
 * IntegrationOutboundGatewayClient.class)} (see {@code IntegrationTaskDispatcherAutoConfiguration}).
 */
@FeignClient(name = "integration-outbound-gateway-client", url = "${outbound-gateway.base-url}")
public interface IntegrationOutboundGatewayClient {

  /**
   * Mirrors {@code OutboundRouteInvoker.invoke(routeName, ctx)}'s own signature exactly --
   * same method shape, just over HTTP instead of a direct Java call.
   */
  @PostMapping(path = "/api/outbound-gateway/invoke/{routeName}", produces = MediaType.APPLICATION_JSON_VALUE)
  Object invoke(@PathVariable("routeName") String routeName, @RequestBody Map<String, Object> ctx);
}
