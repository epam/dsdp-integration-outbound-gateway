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

package com.epam.digital.data.platform.gateway.outbound.resilience;

import static org.assertj.core.api.Assertions.assertThat;

import com.epam.digital.data.platform.gateway.outbound.error.ResponseCode;
import com.epam.digital.data.platform.gateway.outbound.error.SharedExceptionHandler;
import com.epam.digital.data.platform.gateway.outbound.resilience.ResilienceProperties.BackoffStrategy;
import com.epam.digital.data.platform.gateway.outbound.resilience.ResilienceProperties.ResiliencePolicyConfig;
import com.epam.digital.data.platform.gateway.outbound.resilience.ResilienceProperties.Retry;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.apache.camel.Exchange;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.impl.DefaultCamelContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** The resilient-call route on a real Camel context against a real local HTTP backend. */
class ResilientCallRouteTest {

  private static final String JSON = "application/json";

  private final JsonMapper mapper = JsonMapper.builder().build();
  private final AtomicInteger backendCalls = new AtomicInteger();
  private final List<String> requests = new CopyOnWriteArrayList<>();
  private volatile Function<Integer, Reply> backend = n -> new Reply(200, JSON, "{\"ok\":true}", 0);

  private HttpServer server;
  private DefaultCamelContext context;
  private ProducerTemplate producer;

  @BeforeEach
  void startBackend() throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", this::handle);
    server.start();
  }

  @AfterEach
  void stop() throws Exception {
    if (context != null) {
      context.stop();
    }
    server.stop(0);
  }

  @Test
  void aSuccessfulCallPassesStatusContentTypeAndBodyThrough() throws Exception {
    startContext(properties(Map.of()));

    Exchange result = call("/data", "default", null);

    assertThat(status(result)).isEqualTo(200);
    assertThat(result.getMessage().getBody(String.class)).isEqualTo("{\"ok\":true}");
    assertThat(result.getMessage().getHeader(Exchange.CONTENT_TYPE, String.class)).contains(JSON);
    assertThat(backendCalls).hasValue(1);
  }

  @Test
  void aClientErrorIsPassedThroughAndNotRetried() throws Exception {
    backend = n -> new Reply(404, JSON, "{\"error\":\"not found\"}", 0);
    startContext(properties(Map.of()));

    Exchange result = call("/missing", "default", null);

    assertThat(status(result)).isEqualTo(404);
    assertThat(result.getMessage().getBody(String.class)).isEqualTo("{\"error\":\"not found\"}");
    assertThat(backendCalls).hasValue(1);
  }

  @Test
  void aNonJsonClientErrorBecomesAStructuredJsonError() throws Exception {
    backend = n -> new Reply(404, "text/plain", "no stub mapping found", 0);
    startContext(properties(Map.of()));

    Exchange result = call("/missing", "default", null);

    assertThat(status(result)).isEqualTo(404);
    assertThat(mapper.readTree(result.getMessage().getBody(String.class)).get("code").asString())
        .isEqualTo(ResponseCode.NOT_FOUND);
  }

  @Test
  void aTransientFailureIsRetriedAndTheEventualSuccessIsReturned() throws Exception {
    backend = n -> n < 3 ? new Reply(503, JSON, "{}", 0) : new Reply(200, JSON, "{\"ok\":true}", 0);
    startContext(properties(Map.of()));

    Exchange result = call("/flaky", "default", null);

    assertThat(status(result)).isEqualTo(200);
    assertThat(backendCalls).hasValue(3);
  }

  @Test
  void aRetryableFailureThatNeverRecoversIsMappedToTheBackendStatus() throws Exception {
    backend = n -> new Reply(503, JSON, "{}", 0);
    startContext(properties(Map.of()));

    Exchange result = call("/down", "default", null);

    assertThat(status(result)).isEqualTo(503);
    assertThat(mapper.readTree(result.getMessage().getBody(String.class)).get("code").asString())
        .isEqualTo(ResponseCode.SERVICE_UNAVAILABLE);
    assertThat(backendCalls).hasValue(3);
  }

  @Test
  void aServerErrorOutsideTheRetryListIsReportedAfterASingleCall() throws Exception {
    backend = n -> new Reply(500, JSON, "{\"boom\":true}", 0);
    startContext(properties(Map.of()));

    Exchange result = call("/boom", "default", null);

    assertThat(status(result)).isEqualTo(500);
    assertThat(mapper.readTree(result.getMessage().getBody(String.class)).get("code").asString())
        .isEqualTo(ResponseCode.RUNTIME_ERROR);
    assertThat(backendCalls).hasValue(1);
  }

  @Test
  void aPolicyWithoutCircuitBreakerStillRetriesAndPassesSuccessThrough() throws Exception {
    backend = n -> n < 2 ? new Reply(502, JSON, "{}", 0) : new Reply(200, JSON, "{\"ok\":true}", 0);
    startContext(properties(Map.of("registry", partial(false, Duration.ofSeconds(3), null))));

    Exchange result = call("/registry", "registry", null);

    assertThat(status(result)).isEqualTo(200);
    assertThat(backendCalls).hasValue(2);
  }

  @Test
  void aPolicyWithRetryDisabledFailsAfterOneCall() throws Exception {
    backend = n -> new Reply(503, JSON, "{}", 0);
    startContext(properties(Map.of("fast-fail",
        partial(null, null, new Retry(false, null, null, null, null, null)))));

    Exchange result = call("/fast", "fast-fail", null);

    assertThat(status(result)).isEqualTo(503);
    assertThat(backendCalls).hasValue(1);
  }

  @Test
  void anUnknownPolicyNameFallsBackToTheDefaultPolicy() throws Exception {
    startContext(properties(Map.of()));

    Exchange result = call("/data", "no-such-policy", null);

    assertThat(status(result)).isEqualTo(200);
  }

  @Test
  void aCallSlowerThanTheTimeoutIsAbortedWithoutACircuitBreaker() throws Exception {
    backend = n -> new Reply(200, JSON, "{}", 1500);
    startContext(properties(Map.of("registry",
        partial(false, Duration.ofMillis(200), new Retry(false, null, null, null, null, null)))));

    Exchange result = call("/slow", "registry", null);

    assertThat(status(result)).isEqualTo(500);
    assertThat(mapper.readTree(result.getMessage().getBody(String.class)).get("code").asString())
        .isEqualTo(ResponseCode.RUNTIME_ERROR);
  }

  @Test
  void aCallSlowerThanTheTimeoutIsAbortedByTheCircuitBreaker() throws Exception {
    backend = n -> new Reply(200, JSON, "{}", 1500);
    startContext(properties(Map.of("breaker",
        partial(true, Duration.ofMillis(200), new Retry(false, null, null, null, null, null)))));

    Exchange result = call("/slow", "breaker", null);

    assertThat(status(result)).isGreaterThanOrEqualTo(500);
  }

  @Test
  void anOpenCircuitBreakerRejectsCallsWithoutReachingTheBackend() throws Exception {
    backend = n -> new Reply(503, JSON, "{}", 0);
    startContext(properties(Map.of("breaker", new ResiliencePolicyConfig(true, Duration.ofSeconds(5),
        50f, "COUNT_BASED", 2, 2, Duration.ofSeconds(30), 1,
        new Retry(false, null, null, null, null, null)))));

    call("/down", "breaker", null);
    call("/down", "breaker", null);
    int callsBeforeOpen = backendCalls.get();
    Exchange rejected = call("/down", "breaker", null);

    assertThat(callsBeforeOpen).isEqualTo(2);
    assertThat(backendCalls).hasValue(callsBeforeOpen);
    assertThat(status(rejected)).isEqualTo(503);
    assertThat(mapper.readTree(rejected.getMessage().getBody(String.class)).get("code").asString())
        .isEqualTo(ResponseCode.SERVICE_UNAVAILABLE);
  }

  @Test
  void theInboundRequestsOwnTargetHeadersNeverRedirectTheCall() throws Exception {
    startContext(properties(Map.of()));

    Exchange result = call("/intended?x=1", "default", exchange -> {
      exchange.getIn().setHeader(Exchange.HTTP_URI, "/hijacked");
      exchange.getIn().setHeader(Exchange.HTTP_PATH, "/hijacked/path");
      exchange.getIn().setHeader(Exchange.HTTP_QUERY, "evil=1");
      exchange.getIn().setHeader(Exchange.HTTP_URL, "http://evil.example/hijacked");
    });

    assertThat(status(result)).isEqualTo(200);
    assertThat(requests).containsExactly("GET /intended?x=1");
  }

  @Test
  void headersAndBodyTheCallingRouteSetAreSentToTheBackend() throws Exception {
    startContext(properties(Map.of()));

    Exchange result = call("/submit", "default", exchange -> {
      exchange.getIn().setHeader(Exchange.HTTP_METHOD, "POST");
      exchange.getIn().setHeader("X-Access-Token", "citizen-token");
      exchange.getIn().setBody("{\"a\":1}");
    });

    assertThat(status(result)).isEqualTo(200);
    assertThat(requests).containsExactly("POST /submit | X-Access-Token=citizen-token | {\"a\":1}");
  }

  // ---------------------------------------------------------------------------------------------

  private void startContext(ResilienceProperties props) throws Exception {
    props.validate();
    context = new DefaultCamelContext();
    context.addRoutes(new SharedExceptionHandler(mapper));
    context.addRoutes(new ResilientCallRoute(props, new PolicyResolver(props), new RetryPolicyFactory(),
        context.createProducerTemplate(), mapper));
    context.addRoutes(new RouteBuilder() {
      @Override
      public void configure() {
        from("direct:test-call")
            .routeId("test-call")
            .setProperty("registryKey", constant("test-key"))
            .setProperty("policyName", header("policy"))
            .setProperty("targetUrl", header("target"))
            .to("direct:resilient-call");
      }
    });
    context.start();
    producer = context.createProducerTemplate();
  }

  private Exchange call(String path, String policy, java.util.function.Consumer<Exchange> customizer) {
    return producer.send("direct:test-call", exchange -> {
      exchange.getIn().setHeader("policy", policy);
      exchange.getIn().setHeader("target", "http://127.0.0.1:" + server.getAddress().getPort() + path);
      if (customizer != null) {
        customizer.accept(exchange);
      }
    });
  }

  private static int status(Exchange result) {
    Integer code = result.getMessage().getHeader(Exchange.HTTP_RESPONSE_CODE, Integer.class);
    return code == null ? -1 : code;
  }

  /** Fast retries (1 ms) so the suite stays quick; everything else is the built-in default. */
  private static ResilienceProperties properties(Map<String, ResiliencePolicyConfig> named) {
    ResilienceProperties props = new ResilienceProperties();
    ResiliencePolicyConfig base = ResilienceProperties.builtInDefaultPolicy();
    props.setDefaultPolicy(new ResiliencePolicyConfig(null, Duration.ofSeconds(5), null, null, 100,
        100, null, null, new Retry(null, 3, BackoffStrategy.FIXED, Duration.ofMillis(1),
            Duration.ofMillis(5), base.retry().retryableStatusCodes())));
    props.setNamedPolicies(new java.util.LinkedHashMap<>(named));
    return props;
  }

  private static ResiliencePolicyConfig partial(Boolean breaker, Duration timeout, Retry retry) {
    return new ResiliencePolicyConfig(breaker, timeout, null, null, null, null, null, null, retry);
  }

  private void handle(HttpExchange exchange) throws IOException {
    int n = backendCalls.incrementAndGet();
    byte[] requestBody = exchange.getRequestBody().readAllBytes();
    String line = exchange.getRequestMethod() + " " + exchange.getRequestURI();
    String token = exchange.getRequestHeaders().getFirst("X-Access-Token");
    requests.add(token == null && requestBody.length == 0 ? line
        : line + " | X-Access-Token=" + token + " | " + new String(requestBody, StandardCharsets.UTF_8));
    Reply reply = backend.apply(n);
    if (reply.delayMillis() > 0) {
      try {
        Thread.sleep(reply.delayMillis());
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
    byte[] body = reply.body().getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().set("Content-Type", reply.contentType());
    try {
      exchange.sendResponseHeaders(reply.status(), body.length);
      exchange.getResponseBody().write(body);
    } catch (IOException ignored) {
      // the caller gave up (timeout): nothing to answer
    } finally {
      exchange.close();
    }
  }

  private record Reply(int status, String contentType, String body, long delayMillis) {
  }
}
