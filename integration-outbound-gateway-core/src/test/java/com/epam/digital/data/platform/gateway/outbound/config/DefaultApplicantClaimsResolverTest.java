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

package com.epam.digital.data.platform.gateway.outbound.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.epam.digital.data.platform.gateway.outbound.dto.ApplicantClaims;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DefaultApplicantClaimsResolverTest {

  private final DefaultApplicantClaimsResolver resolver = new DefaultApplicantClaimsResolver();

  @Test
  void extractsSubAsKeycloakId() {
    ApplicantClaims claims = resolver.resolve(Map.of("sub", "keycloak-1", "voen", "voen-1"));

    assertThat(claims.getKeycloakId()).isEqualTo("keycloak-1");
  }

  @Test
  void passesThroughEverySituationalClaimToExtraClaimsUnexamined() {
    ApplicantClaims claims = resolver.resolve(Map.of(
        "sub", "keycloak-1",
        "voen", "voen-1",
        "pin", "pin-1",
        "document_number", "doc-1"));

    assertThat(claims.getExtraClaims())
        .containsEntry("voen", "voen-1")
        .containsEntry("pin", "pin-1")
        .containsEntry("document_number", "doc-1")
        .doesNotContainKey("sub");
  }

  @Test
  void missingSubResolvesToNullKeycloakIdRatherThanThrowing() {
    ApplicantClaims claims = resolver.resolve(Map.of());

    assertThat(claims.getKeycloakId()).isNull();
    assertThat(claims.getExtraClaims()).isEmpty();
  }

  @Test
  void nonStringSubIsStringified() {
    ApplicantClaims claims = resolver.resolve(Map.of("sub", 12345));

    assertThat(claims.getKeycloakId()).isEqualTo("12345");
  }
}
