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

import com.epam.digital.data.platform.gateway.outbound.spi.OutboundRouteInvoker;
import java.io.IOException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.apache.camel.CamelContext;
import org.apache.camel.ProducerTemplate;
import org.springframework.stereotype.Component;

/**
 * Default {@link OutboundRouteInvoker}: does exactly what {@link RegistryGatewayRoute} does
 * for the HTTP entrypoint -- {@code .toD("direct:" + routeName)} against the already-loaded
 * {@link CamelContext} -- invoked via a plain Java method call instead of an inbound HTTP
 * request. A thin wrapper, not new routing logic: the same {@code direct:} routes {@link
 * RouteStartupLoader} already registers (HTTP- or Java-triggered alike) are reused verbatim.
 */
@Component
@RequiredArgsConstructor
public class OutboundRouteInvokerImpl implements OutboundRouteInvoker {

  private final CamelContext camelContext;

  @Override
  public Object invoke(String routeName, Map<String, Object> ctx) {
    try (ProducerTemplate producer = camelContext.createProducerTemplate()) {
      return producer.requestBodyAndHeaders("direct:" + routeName, null, ctx);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to close producer template for route: " + routeName, e);
    }
  }
}
