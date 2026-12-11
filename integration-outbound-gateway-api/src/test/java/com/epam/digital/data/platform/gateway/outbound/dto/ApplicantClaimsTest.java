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

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ApplicantClaimsTest {

  @Test
  void builderPopulatesAllFields() {
    ApplicantClaims claims = ApplicantClaims.builder()
        .keycloakId("keycloak-1")
        .extraClaims(Map.of("voen", "voen-1", "pin", "pin-1", "documentNumber", "doc-1"))
        .build();

    assertThat(claims.getKeycloakId()).isEqualTo("keycloak-1");
    assertThat(claims.getExtraClaims())
        .containsEntry("voen", "voen-1")
        .containsEntry("pin", "pin-1")
        .containsEntry("documentNumber", "doc-1");
  }

  @Test
  void extraClaimsDefaultsToEmptyMapWhenNotSet() {
    ApplicantClaims claims = ApplicantClaims.builder().keycloakId("keycloak-1").build();

    assertThat(claims.getExtraClaims()).isEmpty();
  }

  @Test
  void keycloakIdIsOptionalAndDefaultsToNull() {
    ApplicantClaims claims = ApplicantClaims.builder().build();

    assertThat(claims.getKeycloakId()).isNull();
    assertThat(claims.getExtraClaims()).isEmpty();
  }

  @Test
  void equalsHashCodeAndToStringAreValueBased() {
    ApplicantClaims a = ApplicantClaims.builder().keycloakId("1").extraClaims(Map.of("voen", "2")).build();
    ApplicantClaims b = ApplicantClaims.builder().keycloakId("1").extraClaims(Map.of("voen", "2")).build();
    ApplicantClaims c = ApplicantClaims.builder().keycloakId("other").extraClaims(Map.of("voen", "2")).build();

    assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isNotEqualTo(c);
    assertThat(a.toString()).contains("keycloakId").contains("extraClaims");
  }
}
