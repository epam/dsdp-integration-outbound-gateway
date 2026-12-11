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

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.epam.digital.data.platform.gateway.outbound.client.config.IntegrationOutboundGatewayFeignConfig;
import com.epam.digital.data.platform.gateway.outbound.client.config.WireMockConfig;
import com.github.tomakehurst.wiremock.WireMockServer;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.test.context.ContextConfiguration;

@SpringBootTest(classes = IntegrationOutboundGatewayClient.class)
@ContextConfiguration(classes = {WireMockConfig.class, IntegrationOutboundGatewayFeignConfig.class})
@ImportAutoConfiguration({FeignAutoConfiguration.class})
class IntegrationOutboundGatewayClientTest {

  @Autowired
  private IntegrationOutboundGatewayClient client;

  @Autowired
  private WireMockServer mockOutboundGateway;

  @BeforeEach
  void beforeEach() {
    if (!mockOutboundGateway.isRunning()) {
      mockOutboundGateway.start();
    }
    mockOutboundGateway.resetAll();
  }

  @AfterEach
  void afterEach() {
    mockOutboundGateway.stop();
  }

  @Test
  void postsRouteNameAndCtxAndReturnsParsedBody() {
    mockOutboundGateway.stubFor(post(urlEqualTo("/api/outbound-gateway/invoke/my-route"))
        .willReturn(aResponse()
            .withHeader("Content-Type", "application/json")
            .withStatus(200)
            .withBody("{\"ok\":true}")));

    Object result = client.invoke("my-route", Map.of("voen", "123"));

    mockOutboundGateway.verify(postRequestedFor(urlEqualTo("/api/outbound-gateway/invoke/my-route"))
        .withRequestBody(equalToJson("{\"voen\":\"123\"}")));
    assertThat(result).isInstanceOf(Map.class);
    @SuppressWarnings("unchecked")
    Map<String, Object> body = (Map<String, Object>) result;
    assertThat(body).containsEntry("ok", true);
  }
}
