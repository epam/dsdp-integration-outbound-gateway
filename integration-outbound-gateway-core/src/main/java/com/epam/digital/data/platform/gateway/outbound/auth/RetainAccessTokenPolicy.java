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

package com.epam.digital.data.platform.gateway.outbound.auth;

import com.epam.digital.data.platform.gateway.outbound.spi.AccessTokenRetentionPolicy;
import org.apache.camel.Exchange;

/**
 * OSS default: retains the citizen's token as an exchange variable so a {@code
 * citizen-passthrough} route can forward it to Data Factory. Not a new route category --
 * this is an existing Registries/"MyData" route targeting Data Factory instead
 * of an external registry; {@code authMode} is the per-route switch that decides whether this
 * policy's retained token is used (citizen-passthrough) or ignored (system, the default).
 *
 * <p>A deployment that needs the token discarded overrides this with an explicit no-op
 * ({@code DiscardAccessTokenPolicy}). The token is parsed for claims and never retained
 * anywhere. Discarding is deliberate: Camel tracing mode would otherwise surface a live credential.
 */
public class RetainAccessTokenPolicy implements AccessTokenRetentionPolicy {

  public static final String ACCESS_TOKEN_VARIABLE = "jwt.accessToken";

  @Override
  public void apply(Exchange exchange, String accessToken) {
    exchange.setVariable(ACCESS_TOKEN_VARIABLE, accessToken);
  }
}
