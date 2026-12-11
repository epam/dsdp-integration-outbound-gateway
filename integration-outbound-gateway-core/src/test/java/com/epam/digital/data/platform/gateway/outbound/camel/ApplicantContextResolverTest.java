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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.gateway.outbound.dto.ApplicantClaims;
import com.epam.digital.data.platform.gateway.outbound.model.CustomHttpHeaders;
import com.epam.digital.data.platform.gateway.outbound.spi.AccessTokenRetentionPolicy;
import com.epam.digital.data.platform.gateway.outbound.spi.ApplicantClaimsResolver;
import org.apache.camel.Exchange;
import org.apache.camel.impl.DefaultCamelContext;
import org.apache.camel.support.DefaultExchange;
import org.junit.jupiter.api.Test;

class ApplicantContextResolverTest {

  private final ApplicantClaimsResolver claimsResolver = mock(ApplicantClaimsResolver.class);
  private final AccessTokenRetentionPolicy retentionPolicy = mock(AccessTokenRetentionPolicy.class);
  private final ApplicantContextResolver resolver =
      new ApplicantContextResolver(claimsResolver, retentionPolicy);

  @Test
  void parsesTokenAndAppliesRetentionPolicyWhenAccessTokenPresent() {
    Exchange exchange = new DefaultExchange(new DefaultCamelContext());
    exchange.getIn().setHeader(CustomHttpHeaders.X_ACCESS_TOKEN, "the-token");
    ApplicantClaims expected = ApplicantClaims.builder().keycloakId("kc-1").build();
    when(claimsResolver.resolve(anyMap())).thenReturn(expected);

    ApplicantClaims actual = resolver.resolve(exchange);

    assertThat(actual).isEqualTo(expected);
    verify(retentionPolicy).apply(exchange, "the-token");
    assertThat(exchange.getIn().getHeader(CustomHttpHeaders.X_ACCESS_TOKEN)).isNull();
  }

  @Test
  void usesApplicantContextHeaderWhenPresentInsteadOfToken() {
    Exchange exchange = new DefaultExchange(new DefaultCamelContext());
    exchange.getIn().setHeader(CustomHttpHeaders.APPLICANT_CONTEXT, "{\"voen\":\"1\"}");
    ApplicantClaims expected = ApplicantClaims.builder().keycloakId("kc-1").build();
    when(claimsResolver.resolve(anyMap())).thenReturn(expected);

    ApplicantClaims actual = resolver.resolve(exchange);

    assertThat(actual).isEqualTo(expected);
    verify(retentionPolicy, never()).apply(any(), any());
  }

  @Test
  void throwsSecurityExceptionWhenNeitherTokenNorContextPresent() {
    Exchange exchange = new DefaultExchange(new DefaultCamelContext());

    assertThatThrownBy(() -> resolver.resolve(exchange))
        .isInstanceOf(SecurityException.class)
        .hasMessageContaining("X-Access-Token");
  }

  @Test
  void blankHeadersAreTreatedAsAbsent() {
    Exchange exchange = new DefaultExchange(new DefaultCamelContext());
    exchange.getIn().setHeader(CustomHttpHeaders.X_ACCESS_TOKEN, "  ");
    exchange.getIn().setHeader(CustomHttpHeaders.APPLICANT_CONTEXT, "");

    assertThatThrownBy(() -> resolver.resolve(exchange)).isInstanceOf(SecurityException.class);
  }
}
