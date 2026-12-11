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

import org.apache.camel.component.http.HttpClientConfigurer;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;

/**
 * Switches off Apache HttpClient's own retrying (by default it silently repeats a request that
 * was answered with 503 or 429, whatever the method). The {@code resilient-call} route owns
 * retrying through the policy's retry settings; letting the client retry too would multiply the
 * calls to a backend and could repeat a non-idempotent request.
 */
final class NoAutomaticHttpRetries implements HttpClientConfigurer {

  static final String REGISTRY_NAME = "resilientCallNoAutomaticHttpRetries";

  @Override
  public void configureHttpClient(HttpClientBuilder clientBuilder) {
    clientBuilder.disableAutomaticRetries();
  }
}
