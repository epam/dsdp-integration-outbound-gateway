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

import org.apache.camel.Exchange;

/**
 * Decides what happens to the citizen's raw access token after it has been parsed for
 * claims on a Kong/Portal request. Extracted into its own SPI, rather than hardcoded in
 * {@code ApplicantContextResolver}, specifically so that adopting {@code -core} does not
 * silently change a country's existing production behavior.
 *
 * <p>The OSS default ({@code RetainAccessTokenPolicy} in {@code -core}) retains the token so
 * {@code citizen-passthrough} routes can forward it to Data Factory. This is not a new route
 * category -- it is an existing Registries/"MyData" route whose YAML declares
 * {@code authMode: citizen-passthrough} and targets Data Factory instead of an external
 * registry; the {@code authMode} is what decides whether this policy's retained token is
 * used, not a different kind of route.
 * A deployment that needs the token discarded overrides this with an explicit no-op
 * ({@code DiscardAccessTokenPolicy}), which parses claims and never retains the token.
 */
public interface AccessTokenRetentionPolicy {

  /**
   * Called once per Kong/Portal request, after the token has been parsed and validated,
   * and after it has already been removed from its original header (header hygiene is
   * the resolver's job, not this policy's).
   *
   * @param exchange    the current Camel exchange
   * @param accessToken the citizen's raw, already-validated access token
   */
  void apply(Exchange exchange, String accessToken);
}
