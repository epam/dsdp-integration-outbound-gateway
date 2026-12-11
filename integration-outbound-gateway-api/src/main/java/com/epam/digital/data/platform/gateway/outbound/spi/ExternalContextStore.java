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

package com.epam.digital.data.platform.gateway.outbound.spi;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Pluggable correlation store for the provider-correlation record this module writes
 * a route extracts {@code providerApplicationId} from the BSP response and writes
 * it here; {@code integration-inbound-gateway}'s own, independent implementation of the
 * same interface shape reads it back for callback correlation, against the SAME backing
 * MongoDB collection ({@code externalContext}).
 *
 * <p>Deliberately NOT the same Java type as {@code integration-inbound-gateway-api}'s
 * {@code ExternalContextStore} (identical method shape, separate interface) -- sharing one
 * interface class across the two gateways would recreate exactly the cross-repo Maven
 * coupling that already applies to {@code ExternalContextDocument}/{@code
 * ExternalContextRepository} in {@code -core} (both deliberately local, non-shared classes
 * mapping onto the same collection): each gateway integrates with the same storage
 * independently, not with each other's build artifacts.
 */
public interface ExternalContextStore {

  <T> void setVariable(String contextId, String variableName, T value);

  <T> void setVariable(String contextId, String variableName, T value, Duration expiration);

  <T> Optional<T> getVariable(String contextId, String variableName, Class<T> type);

  Map<String, String> getAllVariables(String contextId);

  boolean deleteVariable(String contextId, String variableName);

  boolean deleteContext(String contextId);

  boolean contextExists(String contextId);
}
