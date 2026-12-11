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

import com.epam.digital.data.platform.gateway.outbound.error.StatusCodeResolver;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.NoSuchEndpointException;
import org.apache.camel.RuntimeCamelException;
import org.apache.camel.http.base.HttpOperationFailedException;
import org.springframework.stereotype.Component;

/**
 * Builds the Resilience4j {@link Retry} for a policy, cached per registry key so that the retry
 * log listeners are attached once and metrics accumulate across requests.
 *
 * <p>A retry-disabled policy makes a single attempt. An {@link HttpOperationFailedException} is
 * retried only for the policy's {@code retryableStatusCodes}; connection-level failures are
 * always retried; a {@link NoSuchEndpointException} (a configuration error) never is.
 */
@Component
@Slf4j
public class RetryPolicyFactory {

  private final RetryRegistry retryRegistry = RetryRegistry.ofDefaults();

  public RetryPolicyFactory() {
    retryRegistry.getEventPublisher().onEntryAdded(event -> {
      Retry retry = event.getAddedEntry();
      int maxAttempts = retry.getRetryConfig().getMaxAttempts();
      retry.getEventPublisher().onRetry(e ->
          log.warn("Retry attempt {}/{} for: {} (delay: {}ms)",
              e.getNumberOfRetryAttempts(), maxAttempts, e.getName(),
              e.getWaitInterval().toMillis()));
      retry.getEventPublisher().onError(e ->
          log.warn("All retry attempts exhausted for: {} (HTTP {})", e.getName(),
              StatusCodeResolver.extractStatusCode(e.getLastThrowable())));
    });
  }

  public Retry buildRetry(String key, ResilienceProperties.ResiliencePolicyConfig policy) {
    var retry = policy.retry();
    RetryConfig config = Boolean.TRUE.equals(retry.enabled())
        ? buildRetryConfig(retry)
        : RetryConfig.custom().maxAttempts(1).build();
    return retryRegistry.retry(key, config);
  }

  /** Drops every cached retry; for test isolation. */
  public void clearRegistry() {
    retryRegistry.getAllRetries().forEach(retry -> retryRegistry.remove(retry.getName()));
  }

  private RetryConfig buildRetryConfig(ResilienceProperties.Retry r) {
    var builder = RetryConfig.custom()
        .maxAttempts(r.maxAttempts())
        .retryOnException(e -> isRetryable(e, r));
    switch (r.backoffStrategy()) {
      case FIXED -> builder.waitDuration(r.initialDelay());
      case EXPONENTIAL -> {
        long initial = r.initialDelay().toMillis();
        long max = r.maxDelay().toMillis();
        builder.intervalFunction(
            attempt -> (long) Math.min(Math.scalb(initial, attempt - 1), max));
      }
    }
    return builder.build();
  }

  private boolean isRetryable(Throwable e, ResilienceProperties.Retry retryConfig) {
    Throwable cause = e instanceof RuntimeCamelException && e.getCause() != null
        ? e.getCause() : e;
    if (cause instanceof NoSuchEndpointException) {
      return false;
    }
    if (cause instanceof HttpOperationFailedException httpEx) {
      return retryConfig.retryableStatusCodes().contains(httpEx.getStatusCode());
    }
    return true;
  }
}
