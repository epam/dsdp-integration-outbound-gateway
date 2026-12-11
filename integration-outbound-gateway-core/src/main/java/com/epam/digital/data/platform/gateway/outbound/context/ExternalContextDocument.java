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

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Same collection ({@code externalContext}) and shape as {@code
 * integration-inbound-gateway-core}'s document of the same name -- deliberately NOT a shared
 * Java class (that would be an engine dependency between the two gateways); this is this
 * module's own, independent mapping onto the same backing collection.
 *
 * <p>{@code variables}' accessors are hand-written rather than {@code @Getter}/{@code
 * @Setter}-generated: {@link #getVariables()}/{@link #setVariables(Map)} defensively copy, so
 * callers can't reach into this document's internal map; {@link #putVariable}/{@link
 * #removeVariable} are the mutation path callers (e.g. {@code MongoExternalContextStore}) use
 * instead of {@code getVariables().put(...)}.
 */
@Getter
@Setter
@Document(collection = "externalContext")
public class ExternalContextDocument {

  @Id
  private String contextId;

  @Indexed
  private String systemId;

  private Map<String, Object> variables = new HashMap<>();

  private Instant createdAt;
  private Instant updatedAt;

  public Map<String, Object> getVariables() {
    return new HashMap<>(variables);
  }

  public void setVariables(Map<String, Object> variables) {
    this.variables = variables == null ? new HashMap<>() : new HashMap<>(variables);
  }

  public void putVariable(String name, Object value) {
    variables.put(name, value);
  }

  public boolean removeVariable(String name) {
    return variables.remove(name) != null;
  }
}
