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
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.springframework.stereotype.Component;

/**
 * Exposes {@link OutboundRouteInvoker} over HTTP: {@code POST
 * /api/outbound-gateway/invoke/{routeName}}, body = the {@code ctx} map as JSON.
 *
 * <p>Needed because, in the two canonical installations, {@code
 * integration-outbound-gateway} is <b>never</b> co-located in the same process as {@code
 * integration-inbound-gateway}/{@code integration-task-dispatcher}: in either installation
 * each service is a separate deployable, and the OSS/Global installation runs three fully
 * separate apps. {@link OutboundRouteInvoker} stays a real, in-process Java
 * interface for the case where a future installation *does* co-locate; this endpoint is
 * what {@code integration-inbound-gateway-core}'s default {@code RemoteOutboundRouteInvoker}
 * calls instead, via {@code integration-outbound-gateway-client}, when it doesn't.
 */
@Component
@RequiredArgsConstructor
public class RemoteInvokeRoute extends RouteBuilder {

  private final OutboundRouteInvoker outboundRouteInvoker;

  @Override
  public void configure() {
    from("platform-http:/api/outbound-gateway/invoke/{routeName}?httpMethodRestrict=POST")
        .routeId("remote-invoke")
        .process(this::invokeRoute);
  }

  void invokeRoute(Exchange exchange) {
    String routeName = exchange.getIn().getHeader("routeName", String.class);
    Map<?, ?> rawBody = exchange.getIn().getBody(Map.class);
    Map<String, Object> ctx = new HashMap<>();
    if (rawBody != null) {
      rawBody.forEach((key, value) -> ctx.put(String.valueOf(key), value));
    }
    Object result = outboundRouteInvoker.invoke(routeName, ctx);
    exchange.getIn().setBody(result);
  }
}
