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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.epam.digital.data.platform.gateway.outbound.resilience.ResilienceProperties.BackoffStrategy;
import com.epam.digital.data.platform.gateway.outbound.resilience.ResilienceProperties.ResiliencePolicyConfig;
import com.epam.digital.data.platform.gateway.outbound.resilience.ResilienceProperties.Retry;
import io.github.resilience4j.retry.Retry.Metrics;
import java.net.ConnectException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.camel.NoSuchEndpointException;
import org.apache.camel.http.base.HttpOperationFailedException;
import org.junit.jupiter.api.Test;

class RetryPolicyFactoryTest {

  private final RetryPolicyFactory factory = new RetryPolicyFactory();

  @Test
  void retriesARetryableStatusUpToMaxAttemptsThenGivesUp() {
    AtomicInteger calls = new AtomicInteger();
    var retry = factory.buildRetry("k1", policy(retry(true, 3, BackoffStrategy.FIXED)));

    assertThatThrownBy(() -> retry.executeCallable(() -> {
      calls.incrementAndGet();
      throw http(503);
    })).isInstanceOf(HttpOperationFailedException.class);

    assertThat(calls).hasValue(3);
  }

  @Test
  void doesNotRetryAStatusThatIsNotListed() {
    AtomicInteger calls = new AtomicInteger();
    var retry = factory.buildRetry("k2", policy(retry(true, 3, BackoffStrategy.FIXED)));

    assertThatThrownBy(() -> retry.executeCallable(() -> {
      calls.incrementAndGet();
      throw http(404);
    })).isInstanceOf(HttpOperationFailedException.class);

    assertThat(calls).hasValue(1);
  }

  @Test
  void connectionFailuresAreAlwaysRetried() {
    AtomicInteger calls = new AtomicInteger();
    var retry = factory.buildRetry("k3", policy(retry(true, 3, BackoffStrategy.FIXED)));

    assertThatThrownBy(() -> retry.executeCallable(() -> {
      calls.incrementAndGet();
      throw new ConnectException("refused");
    })).isInstanceOf(ConnectException.class);

    assertThat(calls).hasValue(3);
  }

  @Test
  void aConfigurationErrorIsNeverRetried() {
    AtomicInteger calls = new AtomicInteger();
    var retry = factory.buildRetry("k4", policy(retry(true, 3, BackoffStrategy.FIXED)));

    assertThatThrownBy(() -> retry.executeCallable(() -> {
      calls.incrementAndGet();
      throw new NoSuchEndpointException("no-such-scheme:x");
    })).isInstanceOf(NoSuchEndpointException.class);

    assertThat(calls).hasValue(1);
  }

  @Test
  void aDisabledRetryMakesASingleAttempt() {
    AtomicInteger calls = new AtomicInteger();
    var retry = factory.buildRetry("k5", policy(retry(false, 3, BackoffStrategy.FIXED)));

    assertThatThrownBy(() -> retry.executeCallable(() -> {
      calls.incrementAndGet();
      throw http(503);
    })).isInstanceOf(HttpOperationFailedException.class);

    assertThat(calls).hasValue(1);
  }

  @Test
  void exponentialBackoffDoublesTheDelayAndIsCapped() {
    var retry = factory.buildRetry("k6", policy(new Retry(true, 6, BackoffStrategy.EXPONENTIAL,
        Duration.ofMillis(100), Duration.ofMillis(500), List.of(503))));

    var interval = retry.getRetryConfig().getIntervalBiFunction();
    assertThat(delay(interval, 1)).isEqualTo(100);
    assertThat(delay(interval, 2)).isEqualTo(200);
    assertThat(delay(interval, 3)).isEqualTo(400);
    assertThat(delay(interval, 4)).isEqualTo(500);
    assertThat(delay(interval, 5)).isEqualTo(500);
  }

  @Test
  void theSameKeyReturnsTheSameRetryInstance() {
    var policy = policy(retry(true, 3, BackoffStrategy.FIXED));

    assertThat(factory.buildRetry("same", policy)).isSameAs(factory.buildRetry("same", policy));
    factory.clearRegistry();
    assertThat(factory.buildRetry("same", policy)).isNotNull();
  }

  private static long delay(
      io.github.resilience4j.core.IntervalBiFunction<Object> interval, int attempt) {
    return interval.apply(attempt, io.github.resilience4j.core.functions.Either.right(null));
  }

  private static ResiliencePolicyConfig policy(Retry retry) {
    return new ResiliencePolicyConfig(true, Duration.ofSeconds(5), 50f, "COUNT_BASED", 100, 100,
        Duration.ofSeconds(60), 10, retry);
  }

  private static Retry retry(boolean enabled, int maxAttempts, BackoffStrategy strategy) {
    return new Retry(enabled, maxAttempts, strategy, Duration.ofMillis(1), Duration.ofMillis(5),
        List.of(502, 503, 504));
  }

  private static HttpOperationFailedException http(int status) {
    return new HttpOperationFailedException("http://backend", status, null, null, java.util.Map.of(), "");
  }
}
