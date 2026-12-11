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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.gateway.outbound.spi.OutboundRouteInvoker;
import java.util.Map;
import org.apache.camel.Exchange;
import org.apache.camel.impl.DefaultCamelContext;
import org.apache.camel.support.DefaultExchange;
import org.junit.jupiter.api.Test;

class RemoteInvokeRouteTest {

  private final OutboundRouteInvoker outboundRouteInvoker = mock(OutboundRouteInvoker.class);
  private final RemoteInvokeRoute route = new RemoteInvokeRoute(outboundRouteInvoker);

  @Test
  void configureRegistersTheExpectedRouteDefinition() {
    route.setCamelContext(new DefaultCamelContext());
    route.configure();

    assertThat(route.getRouteCollection().getRoutes()).hasSize(1);
    assertThat(route.getRouteCollection().getRoutes().get(0).getRouteId()).isEqualTo("remote-invoke");
  }

  @Test
  void delegatesToTheInvokerAndSetsTheResultAsBody() {
    Exchange exchange = new DefaultExchange(new DefaultCamelContext());
    exchange.getIn().setHeader("routeName", "my-route");
    Map<String, Object> ctx = Map.of("voen", "123");
    exchange.getIn().setBody(ctx);
    when(outboundRouteInvoker.invoke("my-route", ctx)).thenReturn("invoked-result");

    route.invokeRoute(exchange);

    assertThat(exchange.getIn().getBody()).isEqualTo("invoked-result");
  }
}
