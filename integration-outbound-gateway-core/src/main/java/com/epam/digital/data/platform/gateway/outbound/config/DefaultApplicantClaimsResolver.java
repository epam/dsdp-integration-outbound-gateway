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

import com.epam.digital.data.platform.gateway.outbound.dto.ApplicantClaims;
import com.epam.digital.data.platform.gateway.outbound.spi.ApplicantClaimsResolver;
import java.util.HashMap;
import java.util.Map;

/**
 * OSS default: understands only the one standard OIDC claim every installation can rely on
 * -- {@code sub}, the Keycloak subject -- and otherwise passes whatever else is in
 * {@code rawClaims} straight through to {@code extraClaims} unexamined. It deliberately does
 * NOT hardcode knowledge of situational identity claims like {@code voen}/{@code pin}/
 * {@code documentNumber}; those differ per installation, so a country override is where that
 * meaning lives -- e.g. the token-claims and applicant-context mapping of a service bus
 * gateway, never ported here.
 */
public class DefaultApplicantClaimsResolver implements ApplicantClaimsResolver {

  private static final String SUBJECT_CLAIM = "sub";

  @Override
  public ApplicantClaims resolve(Map<String, Object> rawClaims) {
    Map<String, Object> extraClaims = new HashMap<>(rawClaims);
    String keycloakId = asString(extraClaims.remove(SUBJECT_CLAIM));
    return ApplicantClaims.builder()
        .keycloakId(keycloakId)
        .extraClaims(Map.copyOf(extraClaims))
        .build();
  }

  private String asString(Object value) {
    return value == null ? null : value.toString();
  }
}
