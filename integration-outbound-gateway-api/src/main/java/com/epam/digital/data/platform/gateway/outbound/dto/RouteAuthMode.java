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

package com.epam.digital.data.platform.gateway.outbound.dto;

/**
 * Per-route auth mode, declared in YAML via a {@code setProperty} step named {@code authMode}
 * (the identical convention {@code RouteCacheKeysRegistry} already uses for {@code cacheKeys}).
 */
public enum RouteAuthMode {

  /** Default. Every currently-shipped route keeps this -- {@code X-Bridge-Authorization} only. */
  SYSTEM,

  /**
   * Forward the citizen's own validated token as {@code X-Access-Token}. Only ever a token
   * this gateway's own filter chain already validated for this request, or the verified
   * {@code initiator_access_token} process variable -- never an arbitrary caller-supplied field.
   */
  CITIZEN_PASSTHROUGH,

  /**
   * Same as {@link #CITIZEN_PASSTHROUGH}, but falls back to a system-user client-credentials
   * token if no citizen token is available, mirroring BPMS's own
   * {@code HeaderBuilder.accessTokenHeader()} fallback.
   */
  CITIZEN_PASSTHROUGH_WITH_FALLBACK
}
