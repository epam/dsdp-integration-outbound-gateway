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

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Validates the policy name a YAML route sets with {@code setProperty policyName}: the name must
 * be declared under {@code digital-bridge.resilience.named-policies}, otherwise (with a warning)
 * the default policy is used.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class PolicyResolver {

  public static final String DEFAULT_POLICY_NAME = "default";

  private final ResilienceProperties properties;

  public String resolvePolicyName(String policyName) {
    if (policyName == null || policyName.isEmpty() || DEFAULT_POLICY_NAME.equals(policyName)) {
      return DEFAULT_POLICY_NAME;
    }
    if (properties.getNamedPolicies().containsKey(policyName)) {
      return policyName;
    }
    log.warn("Unknown resilience policy '{}', falling back to '{}'",
        policyName, DEFAULT_POLICY_NAME);
    return DEFAULT_POLICY_NAME;
  }
}
