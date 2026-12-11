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

import java.util.Map;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * Generic claim shape a route's context map is built from. {@code keycloakId} is the one
 * identifier every installation can rely on -- it's the Keycloak subject, present
 * regardless of which country/claims shape produced the token. Everything else a country
 * identifies an applicant by ({@code voen}/{@code pin}/{@code documentNumber}, another
 * installation's own fields) is situational, not common across installations, and so lives
 * in {@code extraClaims} instead of a named field on this DTO -- adding a new identifier
 * claim never requires changing this class.
 *
 * <p>The builder is hand-written, not {@code @Builder}-generated: Lombok's generated
 * {@code extraClaims(Map)} builder setter stores the caller's map reference as-is into the
 * builder's own field (exposing it even before {@code build()} runs), so defensively copying
 * only in this class's constructor isn't enough -- the copy has to happen in the builder
 * setter itself.
 */
@Getter
@ToString
@EqualsAndHashCode
public final class ApplicantClaims {

  private final String keycloakId;
  private final Map<String, Object> extraClaims;

  private ApplicantClaims(String keycloakId, Map<String, Object> extraClaims) {
    this.keycloakId = keycloakId;
    this.extraClaims = extraClaims;
  }

  public static ApplicantClaimsBuilder builder() {
    return new ApplicantClaimsBuilder();
  }

  public static final class ApplicantClaimsBuilder {

    private String keycloakId;
    private Map<String, Object> extraClaims = Map.of();

    private ApplicantClaimsBuilder() {
    }

    public ApplicantClaimsBuilder keycloakId(String keycloakId) {
      this.keycloakId = keycloakId;
      return this;
    }

    public ApplicantClaimsBuilder extraClaims(Map<String, Object> extraClaims) {
      this.extraClaims = extraClaims == null ? Map.of() : Map.copyOf(extraClaims);
      return this;
    }

    public ApplicantClaims build() {
      return new ApplicantClaims(keycloakId, extraClaims);
    }
  }
}
