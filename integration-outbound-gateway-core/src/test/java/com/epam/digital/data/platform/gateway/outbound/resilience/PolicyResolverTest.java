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

import java.util.Map;
import org.junit.jupiter.api.Test;

class PolicyResolverTest {

  private final PolicyResolver resolver = new PolicyResolver(namedPolicies("registry", "fast-fail"));

  @Test
  void aDeclaredNamedPolicyIsKept() {
    assertThat(resolver.resolvePolicyName("registry")).isEqualTo("registry");
    assertThat(resolver.resolvePolicyName("fast-fail")).isEqualTo("fast-fail");
  }

  @Test
  void missingEmptyOrExplicitDefaultResolveToDefault() {
    assertThat(resolver.resolvePolicyName(null)).isEqualTo("default");
    assertThat(resolver.resolvePolicyName("")).isEqualTo("default");
    assertThat(resolver.resolvePolicyName("default")).isEqualTo("default");
  }

  @Test
  void anUnknownPolicyFallsBackToDefault() {
    assertThat(resolver.resolvePolicyName("typo-policy")).isEqualTo("default");
  }

  private static ResilienceProperties namedPolicies(String... names) {
    ResilienceProperties props = new ResilienceProperties();
    Map<String, ResilienceProperties.ResiliencePolicyConfig> policies = new java.util.LinkedHashMap<>();
    for (String name : names) {
      policies.put(name, ResilienceProperties.builtInDefaultPolicy());
    }
    props.setNamedPolicies(policies);
    return props;
  }
}
