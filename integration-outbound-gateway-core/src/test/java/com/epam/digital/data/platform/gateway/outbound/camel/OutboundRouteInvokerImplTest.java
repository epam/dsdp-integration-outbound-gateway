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

import java.util.Map;
import org.apache.camel.CamelContext;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.impl.DefaultCamelContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OutboundRouteInvokerImplTest {

  private CamelContext camelContext;
  private OutboundRouteInvokerImpl invoker;

  @BeforeEach
  void startContextWithEchoRoute() throws Exception {
    camelContext = new DefaultCamelContext();
    camelContext.addRoutes(new RouteBuilder() {
      @Override
      public void configure() {
        from("direct:my-route")
            .routeId("my-route")
            .process(exchange -> exchange.getIn().setBody(
                "echo:" + exchange.getIn().getHeader("voen")));
      }
    });
    camelContext.start();
    invoker = new OutboundRouteInvokerImpl(camelContext);
  }

  @AfterEach
  void stopContext() {
    camelContext.stop();
  }

  @Test
  void invokesTheNamedDirectRouteAndReturnsItsResult() {
    Object result = invoker.invoke("my-route", Map.of("voen", "123"));

    assertThat(result).isEqualTo("echo:123");
  }
}
