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

import com.epam.digital.data.platform.gateway.outbound.dto.ApplicantClaims;
import com.epam.digital.data.platform.gateway.outbound.model.CustomHttpHeaders;
import com.epam.digital.data.platform.gateway.outbound.spi.AccessTokenRetentionPolicy;
import com.epam.digital.data.platform.gateway.outbound.spi.ApplicantClaimsResolver;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.Exchange;
import org.springframework.stereotype.Component;

/**
 * Resolves Applicant-Context and extracts JWT claims. Handles two traffic sources
 * uniformly -- nothing here restricts either source to a particular route category:
 * <ul>
 *   <li>Kong (Portal): {@code X-Access-Token} present -> parse JWT -> derive claims</li>
 *   <li>Orchestration Service: {@code Applicant-Context} present -> use as-is</li>
 * </ul>
 *
 * <p>Stays a single, shared, unforked class -- a country overrides only the
 * {@link AccessTokenRetentionPolicy} bean, never this class itself.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApplicantContextResolver {

  private final ApplicantClaimsResolver claimsResolver;
  private final AccessTokenRetentionPolicy retentionPolicy;

  public ApplicantClaims resolve(Exchange exchange) {
    String accessToken = (String) exchange.getIn().removeHeader(CustomHttpHeaders.X_ACCESS_TOKEN);
    String applicantContext = exchange.getIn().getHeader(CustomHttpHeaders.APPLICANT_CONTEXT, String.class);

    boolean hasToken = accessToken != null && !accessToken.isBlank();
    boolean hasContext = applicantContext != null && !applicantContext.isBlank();

    if (!hasToken && !hasContext) {
      throw new SecurityException("Missing X-Access-Token and Applicant-Context");
    }

    Map<String, Object> rawClaims;
    if (hasContext) {
      rawClaims = decodeApplicantContext();
    } else {
      rawClaims = parseJwtClaims();
      // header hygiene: never forward the token via its original header downstream,
      // regardless of retention policy
      retentionPolicy.apply(exchange, accessToken);
      log.debug("Access token parsed for claims; retention policy decides what, if anything, is kept");
    }

    return claimsResolver.resolve(rawClaims);
  }

  private Map<String, Object> decodeApplicantContext() {
    // PoC stub: a real implementation base64-decodes + deserializes the same TokenClaimsDto
    // shape RegistryGatewayRoute itself already derives when it builds Applicant-Context
    // from a parsed JWT (see the service bus gateway's ApplicantContextMapper). Takes no
    // input today because the stub is a no-op; the real implementation will take the
    // Applicant-Context header value back as its parameter.
    return Map.of();
  }

  private Map<String, Object> parseJwtClaims() {
    // PoC stub: a real implementation delegates to TokenParser (JWT signature/exp
    // validation + claim extraction), kept out of this PoC's scope. Takes no input today
    // because the stub is a no-op; the real implementation will take the access token back
    // as its parameter.
    return Map.of();
  }
}
