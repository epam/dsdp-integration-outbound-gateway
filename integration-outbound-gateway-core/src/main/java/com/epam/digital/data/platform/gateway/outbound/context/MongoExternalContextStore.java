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

package com.epam.digital.data.platform.gateway.outbound.context;

import com.epam.digital.data.platform.gateway.outbound.spi.ExternalContextStore;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * This module's own, independent {@link ExternalContextStore} implementation -- used
 * WRITE-only in practice (a route extracts {@code providerApplicationId} from the BSP
 * response and writes the correlation record here). No dependency on {@code
 * integration-inbound-gateway} at all, neither its engine nor its API module -- this
 * module integrates with the SAME backing MongoDB collection ({@code externalContext})
 * that module's own, separately-implemented bean reads from, via its own local {@code -api}
 * interface of identical shape (same pattern already used for {@code
 * ExternalContextDocument}/{@code ExternalContextRepository}, below).
 *
 * <p>Deployment consequence: {@code integration-outbound-gateway-app} gets a real MongoDB
 * dependency, which it does not have otherwise (the service is stateless without it).
 */
@RequiredArgsConstructor
public class MongoExternalContextStore implements ExternalContextStore {

  private final ExternalContextRepository repository;

  @Override
  public <T> void setVariable(String contextId, String variableName, T value) {
    ExternalContextDocument doc = repository.findById(contextId).orElseGet(() -> newDocument(contextId));
    doc.putVariable(variableName, value);
    doc.setUpdatedAt(Instant.now());
    repository.save(doc);
  }

  @Override
  public <T> void setVariable(String contextId, String variableName, T value, Duration expiration) {
    // PoC: expiration accepted for interface parity, not yet enforced -- see
    // integration-inbound-gateway-core's MongoExternalContextStore javadoc for the same note.
    setVariable(contextId, variableName, value);
  }

  @Override
  public <T> Optional<T> getVariable(String contextId, String variableName, Class<T> type) {
    return repository.findById(contextId)
        .map(doc -> doc.getVariables().get(variableName))
        .filter(type::isInstance)
        .map(type::cast);
  }

  @Override
  public Map<String, String> getAllVariables(String contextId) {
    return repository.findById(contextId)
        .map(doc -> doc.getVariables().entrySet().stream()
            .collect(java.util.stream.Collectors.toMap(
                Map.Entry::getKey, e -> String.valueOf(e.getValue()))))
        .orElse(Map.of());
  }

  @Override
  public boolean deleteVariable(String contextId, String variableName) {
    return repository.findById(contextId)
        .map(doc -> {
          boolean removed = doc.removeVariable(variableName);
          if (removed) {
            repository.save(doc);
          }
          return removed;
        })
        .orElse(false);
  }

  @Override
  public boolean deleteContext(String contextId) {
    if (!repository.existsById(contextId)) {
      return false;
    }
    repository.deleteById(contextId);
    return true;
  }

  @Override
  public boolean contextExists(String contextId) {
    return repository.existsById(contextId);
  }

  private ExternalContextDocument newDocument(String contextId) {
    ExternalContextDocument doc = new ExternalContextDocument();
    doc.setContextId(contextId);
    doc.setCreatedAt(Instant.now());
    return doc;
  }
}
