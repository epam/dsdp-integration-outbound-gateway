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

package com.epam.digital.data.platform.gateway.outbound.camel;

import lombok.RequiredArgsConstructor;
import org.apache.camel.builder.RouteConfigurationBuilder;
import org.springframework.stereotype.Component;

/**
 * Header allow-list for every route that starts at a {@code platform-http:} endpoint: all inbound
 * headers except {@code gateway.forwarded-headers} are removed before the route runs, so a
 * caller's cookies, credentials and the like never reach a backend a route calls. The list must
 * include the headers the gateway itself reads ({@code X-Access-Token}, {@code
 * Applicant-Context}, {@code routeName}). Does nothing while the list is empty.
 */
@Component
@RequiredArgsConstructor
public class GatewayRequestInterceptor extends RouteConfigurationBuilder {

  private final GatewayHeadersProperties headersProperties;

  @Override
  public void configuration() {
    String[] forwardedHeaders = headersProperties.getForwardedHeaders().toArray(new String[0]);
    if (forwardedHeaders.length == 0) {
      return;
    }
    routeConfiguration()
        .interceptFrom("platform-http:*")
        .removeHeaders("*", forwardedHeaders);
  }
}
