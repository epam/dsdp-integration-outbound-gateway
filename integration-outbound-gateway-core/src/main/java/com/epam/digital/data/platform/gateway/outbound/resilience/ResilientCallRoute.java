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

import com.epam.digital.data.platform.gateway.outbound.error.ExceptionResponseProcessor;
import com.epam.digital.data.platform.gateway.outbound.error.StatusCodeResolver;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ForkJoinPool;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.Exchange;
import org.apache.camel.Message;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.http.base.HttpOperationFailedException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * {@code direct:resilient-call}: the one place a YAML route's outbound HTTP call goes through, so
 * every call gets the same circuit breaker, timeout and retry.
 *
 * <p>A calling route sets the exchange property {@code targetUrl} (and, optionally, {@code
 * registryKey} -- a label for logs and for the retry/breaker instance -- and {@code policyName}),
 * the HTTP verb and body, and then calls {@code direct:resilient-call}. The backend's status,
 * content type and body come back on the exchange unchanged for 2xx and non-retryable 4xx
 * answers; retryable failures are retried and, once exhausted, rethrown for
 * {@code SharedExceptionHandler} to turn into a JSON error with the backend's status.
 *
 * <pre>
 *   direct:resilient-call
 *     -> resolvePolicyName
 *     -> toD("direct:resilient-call-${policyName}")
 *          breaker on : circuitBreaker { retryableHttpCall } onFallback { rethrow }
 *          breaker off: retryableHttpCall under a TimeLimiter
 *     -> cleanHeadersAndSetResponse
 * </pre>
 *
 * <p>Left to an installation's own layer: audit events and response caching.
 */
@Component
@Slf4j
public class ResilientCallRoute extends RouteBuilder {

  public static final String BACKEND_STATUS_CODE = "backendStatusCode";
  static final String BACKEND_RESPONSE_BODY = "backendResponseBody";

  private static final String REGISTRY_KEY = "registryKey";
  private static final String UNKNOWN_KEY = "unknown";
  private static final String POLICY_NAME = "policyName";
  private static final String RESULT_BODY = "resultBody";
  private static final String RESULT_STATUS = "resultStatus";
  private static final String RESULT_CONTENT_TYPE = "resultContentType";
  private static final String RESULT_CONTENT_LENGTH = "resultContentLength";
  private static final String RESULT_CONTENT_DISPOSITION = "resultContentDisposition";

  private final ResilienceProperties.ResiliencePolicyConfig defaultPolicy;
  private final Map<String, ResilienceProperties.ResiliencePolicyConfig> namedPolicies;
  private final PolicyResolver policyResolver;
  private final RetryPolicyFactory retryPolicyFactory;
  private final ProducerTemplate producerTemplate;
  private final ObjectMapper objectMapper;
  private final ExecutorService timeLimiterExecutor = ForkJoinPool.commonPool();

  public ResilientCallRoute(
      ResilienceProperties properties,
      PolicyResolver policyResolver,
      RetryPolicyFactory retryPolicyFactory,
      ProducerTemplate producerTemplate,
      ObjectMapper objectMapper) {
    this.defaultPolicy = properties.getDefaultPolicy();
    this.namedPolicies = Map.copyOf(properties.getNamedPolicies());
    this.policyResolver = policyResolver;
    this.retryPolicyFactory = retryPolicyFactory;
    this.producerTemplate = producerTemplate;
    this.objectMapper = objectMapper;
  }

  @Override
  public void configure() {
    getContext().getRegistry().bind(
        NoAutomaticHttpRetries.REGISTRY_NAME, new NoAutomaticHttpRetries());

    from("direct:resilient-call")
        .routeId("resilient-call")
        .process(this::resolvePolicyName)
        .toD("direct:resilient-call-${exchangeProperty.policyName}")
        .process(this::cleanHeadersAndSetResponse);

    buildPolicyRoute(PolicyResolver.DEFAULT_POLICY_NAME, defaultPolicy);
    namedPolicies.forEach((name, policy) ->
        buildPolicyRoute(name, policy.resolveWith(defaultPolicy)));
  }

  private void resolvePolicyName(Exchange exchange) {
    exchange.setProperty(POLICY_NAME,
        policyResolver.resolvePolicyName(exchange.getProperty(POLICY_NAME, String.class)));
  }

  /**
   * One sub-route per policy, each with its own circuit-breaker instance. With the breaker the
   * retrying call runs inside the {@code circuitBreaker()} EIP (which also enforces the timeout);
   * without it a standalone {@link TimeLimiter} bounds the call.
   */
  private void buildPolicyRoute(
      String name, ResilienceProperties.ResiliencePolicyConfig policy) {
    if (Boolean.TRUE.equals(policy.circuitBreakerEnabled())) {
      from("direct:resilient-call-" + name)
          .routeId("resilient-call-" + name)
          .circuitBreaker()
              .resilience4jConfiguration()
                  .failureRateThreshold(policy.failureRateThreshold())
                  .slidingWindowType(policy.slidingWindowType())
                  .slidingWindowSize(policy.slidingWindowSize())
                  .minimumNumberOfCalls(policy.minimumNumberOfCalls())
                  .waitDurationInOpenState(policy.waitDurationInOpenState().toString())
                  .permittedNumberOfCallsInHalfOpenState(
                      policy.permittedNumberOfCallsInHalfOpenState())
                  .timeoutEnabled(true)
                  .timeoutDuration(policy.timeoutDuration().toString())
              .end()
              .process(exchange -> retryableHttpCall(exchange, policy))
          .onFallback()
              .process(this::logFallbackReason)
              .process(exchange -> {
                Exception cause = exchange.getProperty(Exchange.EXCEPTION_CAUGHT, Exception.class);
                if (cause == null) {
                  throw new IllegalStateException(
                      "Circuit breaker fallback triggered without a caught exception");
                }
                throw cause;
              })
              .end();
    } else {
      from("direct:resilient-call-" + name)
          .routeId("resilient-call-" + name)
          .process(exchange -> timeLimitedRetryableHttpCall(exchange, policy));
    }
  }

  void logFallbackReason(Exchange exchange) {
    String key = exchange.getProperty(REGISTRY_KEY, UNKNOWN_KEY, String.class);
    Exception cause = exchange.getProperty(Exchange.EXCEPTION_CAUGHT, Exception.class);

    if (cause instanceof CallNotPermittedException) {
      log.warn("Circuit breaker is OPEN, skipping call for: {}", key);
      exchange.setProperty(BACKEND_STATUS_CODE, 503);
      return;
    }

    int statusCode = StatusCodeResolver.extractStatusCode(cause);
    exchange.setProperty(BACKEND_STATUS_CODE, statusCode);
    String responseBody = extractResponseBody(cause);
    if (responseBody != null) {
      exchange.setProperty(BACKEND_RESPONSE_BODY, responseBody);
    }
    log.warn("Fallback triggered for: {} (HTTP {})", key, statusCode);
  }

  String extractResponseBody(Throwable ex) {
    if (ex == null) {
      return null;
    }
    if (ex instanceof HttpOperationFailedException httpEx) {
      return httpEx.getResponseBody();
    }
    if (ex.getCause() != null && ex.getCause() != ex) {
      return extractResponseBody(ex.getCause());
    }
    return null;
  }

  private void retryableHttpCall(
      Exchange exchange, ResilienceProperties.ResiliencePolicyConfig policy) throws Exception {
    String targetUrl = exchange.getProperty("targetUrl", String.class);
    String key = exchange.getProperty(REGISTRY_KEY, UNKNOWN_KEY, String.class);
    Retry retry = retryPolicyFactory.buildRetry(key, policy);

    retry.executeCallable(() -> {
      sendRequest(exchange, targetUrl, policy.retry().retryableStatusCodes());
      return null;
    });
  }

  private void timeLimitedRetryableHttpCall(
      Exchange exchange, ResilienceProperties.ResiliencePolicyConfig policy) throws Exception {
    TimeLimiter timeLimiter = TimeLimiter.of(policy.timeoutDuration());
    Callable<Void> call = () -> {
      retryableHttpCall(exchange, policy);
      return null;
    };
    timeLimiter.executeFutureSupplier(() -> timeLimiterExecutor.submit(call));
  }

  /**
   * Sends one HTTP request. {@code throwExceptionOnFailure=false} lets 4xx answers come back as
   * ordinary messages whose body and status are passed through; 5xx and the policy's retryable
   * statuses are thrown so that retry and breaker see them.
   */
  private void sendRequest(
      Exchange exchange, String targetUrl, List<Integer> retryableStatusCodes) throws Exception {
    String endpointUrl = targetUrl
        + (targetUrl.contains("?") ? "&" : "?")
        + "throwExceptionOnFailure=false&httpClientConfigurer=#"
        + NoAutomaticHttpRetries.REGISTRY_NAME;

    Exchange request = exchange.copy();
    dropInboundRequestTarget(request.getMessage());
    Exchange result = producerTemplate.send(endpointUrl, request);

    if (result.getException() != null) {
      log.warn("Connection failure for [{}]: {}", targetUrl, result.getException().getMessage());
      throw result.getException();
    }

    Integer status = result.getMessage().getHeader(Exchange.HTTP_RESPONSE_CODE, Integer.class);
    boolean json = isJson(result.getMessage());
    Object responseBody = json
        ? result.getMessage().getBody(String.class)
        : result.getMessage().getBody(byte[].class);

    if (status != null && (status >= 500 || retryableStatusCodes.contains(status))) {
      throw new HttpOperationFailedException(
          targetUrl, status, null, null, Map.of(), getResponseBody(json, responseBody));
    }

    if (status != null && status >= 400 && !json) {
      exchange.setProperty(RESULT_BODY,
          ExceptionResponseProcessor.buildErrorBody(objectMapper, status));
      exchange.setProperty(RESULT_STATUS, status);
      exchange.setProperty(RESULT_CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
      return;
    }

    exchange.setProperty(RESULT_BODY, responseBody);
    exchange.setProperty(RESULT_STATUS, status);
    exchange.setProperty(RESULT_CONTENT_TYPE,
        result.getMessage().getHeader(Exchange.CONTENT_TYPE));
    exchange.setProperty(RESULT_CONTENT_LENGTH,
        result.getMessage().getHeader(Exchange.CONTENT_LENGTH));
    exchange.setProperty(RESULT_CONTENT_DISPOSITION,
        result.getMessage().getHeader(HttpHeaders.CONTENT_DISPOSITION, String.class));
  }

  /**
   * The HTTP producer lets these headers -- set by the inbound platform-http request -- override
   * the target URL, path and query string; the call must go to {@code targetUrl} only.
   */
  private static void dropInboundRequestTarget(Message message) {
    message.removeHeader(Exchange.HTTP_URI);
    message.removeHeader(Exchange.HTTP_PATH);
    message.removeHeader(Exchange.HTTP_URL);
    message.removeHeader(Exchange.HTTP_QUERY);
  }

  private static String getResponseBody(boolean json, Object responseBody) {
    if (json) {
      return (String) responseBody;
    } else if (responseBody != null) {
      return new String((byte[]) responseBody, StandardCharsets.UTF_8);
    }
    return null;
  }

  /** Replaces the exchange's message with the backend answer collected by the call. */
  private void cleanHeadersAndSetResponse(Exchange exchange) {
    Object body = exchange.getProperty(RESULT_BODY);
    Integer status = exchange.getProperty(RESULT_STATUS, Integer.class);
    Object contentType = exchange.getProperty(RESULT_CONTENT_TYPE);
    Object contentLength = exchange.getProperty(RESULT_CONTENT_LENGTH);
    Object contentDisposition = exchange.getProperty(RESULT_CONTENT_DISPOSITION);

    var message = exchange.getMessage();
    message.setBody(body);
    message.removeHeaders("*");
    if (status != null) {
      message.setHeader(Exchange.HTTP_RESPONSE_CODE, status);
    }
    if (contentType != null) {
      message.setHeader(Exchange.CONTENT_TYPE, contentType);
    }
    if (contentLength != null) {
      message.setHeader(Exchange.CONTENT_LENGTH, contentLength);
    }
    if (contentDisposition != null) {
      message.setHeader(HttpHeaders.CONTENT_DISPOSITION, contentDisposition);
    }
  }

  private boolean isJson(Message message) {
    String contentType = message.getHeader(Exchange.CONTENT_TYPE, String.class);
    return contentType != null
        && contentType.toLowerCase().contains(MediaType.APPLICATION_JSON_VALUE);
  }
}
