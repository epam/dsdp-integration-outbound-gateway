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
 * Supplies the Camel YAML route catalog this gateway should load at startup.
 *
 * <p>Route content is data, not code: a country-specific implementation (filesystem,
 * S3, a mounted ConfigMap) decides where the YAML actually comes from. The engine ({@code RouteStartupLoader} in
 * {@code -core}) only ever sees the maps this interface returns.
 *
 * <p>Two categories, kept separate because they have different dispatch shapes:
 * <ul>
 *   <li>{@code registries}: {@code direct:}-only routes, reached exclusively through the
 *       single shared {@code {routeName}} dispatcher. Typical caller: citizen (Kong/Portal).</li>
 *   <li>{@code services}: each route owns its own dedicated {@code platform-http:} path.
 *       Typical caller: Orchestration Service, or the in-process {@link OutboundRouteInvoker}.</li>
 * </ul>
 */
public interface RouteProvider {

  /**
   * @return registry route YAML, keyed by filename (e.g. {@code "my-bank-account.yaml"})
   */
  Map<String, String> getRegistryRoutes();

  /**
   * @return service route YAML, keyed by filename
   */
  Map<String, String> getServiceRoutes();
}
