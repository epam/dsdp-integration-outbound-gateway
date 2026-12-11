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

import java.util.Map;

/**
 * The "internal interface for trigger operations" called out in the design brief: lets
 * {@code integration-task-dispatcher} invoke a registered outbound route in-process, without
 * an HTTP hop back through Kong. {@code integration-task-dispatcher} is the ONLY legitimate
 * caller -- {@code integration-inbound-gateway} has no relationship to this interface at all.
 *
 * <p>Not restricted to one route category -- it can target a registry route (including one
 * that targets Data Factory instead of an external registry -- not a separate category,
 * just a different target + {@code authMode} on the same Registries/"MyData" route) or a
 * service route, by name, identically.
 */
public interface OutboundRouteInvoker {

  /**
   * Invokes a registered outbound route by name, in-process.
   *
   * @param routeName matches the YAML route's {@code id} (the same name {@link RouteProvider}
   *                  loads by)
   * @param ctx       the route's input context -- generalizes what the registry dispatcher
   *                  builds from JWT claims ({@code keycloakId}/{@code baseUrl}, plus whatever
   *                  optional identity claims -- {@code voen}, {@code pin}, {@code
   *                  documentNumber}, etc. -- a given installation's {@code
   *                  ApplicantClaimsResolver} puts in {@code extraClaims}) into an arbitrary
   *                  map. A route
   *                  that needs to write a correlation record expects the caller to
   *                  have put {@code applicationId}/{@code systemId}/{@code fileIds} here. For
   *                  calls originating from a BPMN worker with no live HTTP request (no JWT
   *                  to extract), the caller is responsible for putting the citizen's token
   *                  under {@code ctx.put("accessToken", initiatorToken)} if the target route
   *                  declares {@code authMode: citizen-passthrough}.
   * @return the route's resulting exchange body
   */
  Object invoke(String routeName, Map<String, Object> ctx);
}
