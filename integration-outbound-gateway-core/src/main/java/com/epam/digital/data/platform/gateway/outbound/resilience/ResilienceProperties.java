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

import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Resilience settings of the {@code resilient-call} route, bound to
 * {@code digital-bridge.resilience}.
 *
 * <p>{@code default-policy} applies when a route sets no {@code policyName}; any field left out
 * is taken from {@link #builtInDefaultPolicy()}, so the route works with no configuration at all.
 * {@code named-policies} are partial: a route selects one with
 * {@code setProperty policyName} and every field it leaves unset inherits from the default.
 */
@ConfigurationProperties(prefix = "digital-bridge.resilience")
@Component
@Data
public class ResilienceProperties {

  private ResiliencePolicyConfig defaultPolicy;

  private Map<String, ResiliencePolicyConfig> namedPolicies = new LinkedHashMap<>();

  @PostConstruct
  void validate() {
    if (namedPolicies.containsKey(PolicyResolver.DEFAULT_POLICY_NAME)) {
      throw new IllegalStateException(
          "digital-bridge.resilience.named-policies must not contain "
              + "reserved key 'default' -- use default-policy instead");
    }
    defaultPolicy = defaultPolicy == null
        ? builtInDefaultPolicy() : defaultPolicy.resolveWith(builtInDefaultPolicy());
  }

  /** The policy used for every field that is not configured. */
  public static ResiliencePolicyConfig builtInDefaultPolicy() {
    return new ResiliencePolicyConfig(
        true, Duration.ofSeconds(30), 50f, "COUNT_BASED", 100, 100, Duration.ofSeconds(60), 10,
        new Retry(true, 3, BackoffStrategy.EXPONENTIAL, Duration.ofMillis(100),
            Duration.ofSeconds(30), List.of(502, 503, 504, 408, 429, 424)));
  }

  /**
   * Complete resilience policy. Every field is a reference type so that a named (partial) policy
   * can leave it {@code null} and inherit it via {@link #resolveWith}.
   *
   * @param circuitBreakerEnabled                 whether the circuit-breaker EIP wraps the call
   * @param timeoutDuration                       overall timeout of one call (all retries)
   * @param failureRateThreshold                  failure rate (%) that opens the breaker
   * @param slidingWindowType                     {@code COUNT_BASED} or {@code TIME_BASED}
   * @param slidingWindowSize                     size of the sliding window
   * @param minimumNumberOfCalls                  calls needed before the breaker can open
   * @param waitDurationInOpenState               how long the breaker stays open
   * @param permittedNumberOfCallsInHalfOpenState calls allowed while half-open
   * @param retry                                 retry settings
   */
  public record ResiliencePolicyConfig(
      Boolean circuitBreakerEnabled,
      Duration timeoutDuration,
      Float failureRateThreshold,
      String slidingWindowType,
      Integer slidingWindowSize,
      Integer minimumNumberOfCalls,
      Duration waitDurationInOpenState,
      Integer permittedNumberOfCallsInHalfOpenState,
      Retry retry) {

    /** A copy with every {@code null} field filled from {@code defaults}. */
    public ResiliencePolicyConfig resolveWith(ResiliencePolicyConfig defaults) {
      return new ResiliencePolicyConfig(
          circuitBreakerEnabled != null ? circuitBreakerEnabled : defaults.circuitBreakerEnabled(),
          timeoutDuration != null ? timeoutDuration : defaults.timeoutDuration(),
          failureRateThreshold != null ? failureRateThreshold : defaults.failureRateThreshold(),
          slidingWindowType != null ? slidingWindowType : defaults.slidingWindowType(),
          slidingWindowSize != null ? slidingWindowSize : defaults.slidingWindowSize(),
          minimumNumberOfCalls != null ? minimumNumberOfCalls : defaults.minimumNumberOfCalls(),
          waitDurationInOpenState != null
              ? waitDurationInOpenState : defaults.waitDurationInOpenState(),
          permittedNumberOfCallsInHalfOpenState != null
              ? permittedNumberOfCallsInHalfOpenState
              : defaults.permittedNumberOfCallsInHalfOpenState(),
          retry != null ? retry.resolveWith(defaults.retry()) : defaults.retry());
    }
  }

  /**
   * Retry settings.
   *
   * @param enabled              {@code false} makes a single attempt
   * @param maxAttempts          maximum number of attempts, the first call included
   * @param backoffStrategy      delay growth between attempts
   * @param initialDelay         first delay
   * @param maxDelay             cap of the exponential delay
   * @param retryableStatusCodes HTTP statuses that trigger a retry
   */
  public record Retry(
      Boolean enabled,
      Integer maxAttempts,
      BackoffStrategy backoffStrategy,
      Duration initialDelay,
      Duration maxDelay,
      List<Integer> retryableStatusCodes) {

    /** A copy with every {@code null} field filled from {@code defaults}. */
    public Retry resolveWith(Retry defaults) {
      if (defaults == null) {
        return this;
      }
      return new Retry(
          enabled != null ? enabled : defaults.enabled(),
          maxAttempts != null ? maxAttempts : defaults.maxAttempts(),
          backoffStrategy != null ? backoffStrategy : defaults.backoffStrategy(),
          initialDelay != null ? initialDelay : defaults.initialDelay(),
          maxDelay != null ? maxDelay : defaults.maxDelay(),
          retryableStatusCodes != null ? retryableStatusCodes : defaults.retryableStatusCodes());
    }
  }

  public enum BackoffStrategy {
    /** {@code delay = min(initialDelay * 2^(attempt-1), maxDelay)} */
    EXPONENTIAL,
    /** {@code delay = initialDelay} */
    FIXED
  }
}
