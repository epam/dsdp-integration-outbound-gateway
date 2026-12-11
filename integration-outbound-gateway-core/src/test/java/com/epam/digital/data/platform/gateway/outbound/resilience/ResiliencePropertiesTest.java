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
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ResiliencePropertiesTest {

  @Test
  void worksWithNoConfigurationAtAll() {
    ResilienceProperties props = new ResilienceProperties();
    props.validate();

    ResiliencePolicyConfig policy = props.getDefaultPolicy();
    assertThat(policy.circuitBreakerEnabled()).isTrue();
    assertThat(policy.timeoutDuration()).isEqualTo(Duration.ofSeconds(30));
    assertThat(policy.retry().maxAttempts()).isEqualTo(3);
    assertThat(policy.retry().backoffStrategy()).isEqualTo(BackoffStrategy.EXPONENTIAL);
    assertThat(policy.retry().retryableStatusCodes()).containsExactly(502, 503, 504, 408, 429, 424);
  }

  @Test
  void aPartialDefaultPolicyIsCompletedFromTheBuiltInOne() {
    ResilienceProperties props = new ResilienceProperties();
    props.setDefaultPolicy(new ResiliencePolicyConfig(null, null, null, null, null, null, null, null,
        new Retry(null, 5, null, null, null, null)));
    props.validate();

    assertThat(props.getDefaultPolicy().retry().maxAttempts()).isEqualTo(5);
    assertThat(props.getDefaultPolicy().retry().retryableStatusCodes())
        .containsExactly(502, 503, 504, 408, 429, 424);
    assertThat(props.getDefaultPolicy().timeoutDuration()).isEqualTo(Duration.ofSeconds(30));
  }

  @Test
  void aNamedPolicyInheritsEveryFieldItLeavesOut() {
    ResiliencePolicyConfig registry = new ResiliencePolicyConfig(false, Duration.ofSeconds(3),
        null, null, null, null, null, null, null);

    ResiliencePolicyConfig resolved = registry.resolveWith(ResilienceProperties.builtInDefaultPolicy());

    assertThat(resolved.circuitBreakerEnabled()).isFalse();
    assertThat(resolved.timeoutDuration()).isEqualTo(Duration.ofSeconds(3));
    assertThat(resolved.retry().enabled()).isTrue();
    assertThat(resolved.slidingWindowSize()).isEqualTo(100);
  }

  @Test
  void aNamedRetryOverridesOnlyTheFieldsItSets() {
    Retry noRetry = new Retry(false, null, null, null, null, List.of());

    Retry resolved = noRetry.resolveWith(ResilienceProperties.builtInDefaultPolicy().retry());

    assertThat(resolved.enabled()).isFalse();
    assertThat(resolved.maxAttempts()).isEqualTo(3);
    assertThat(resolved.retryableStatusCodes()).isEmpty();
  }

  @Test
  void theReservedDefaultNameCannotBeANamedPolicy() {
    ResilienceProperties props = new ResilienceProperties();
    props.setNamedPolicies(Map.of("default", ResilienceProperties.builtInDefaultPolicy()));

    assertThatThrownBy(props::validate)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("reserved key 'default'");
  }
}
