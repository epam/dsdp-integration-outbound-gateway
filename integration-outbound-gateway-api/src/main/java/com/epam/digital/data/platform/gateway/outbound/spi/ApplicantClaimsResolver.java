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

import com.epam.digital.data.platform.gateway.outbound.dto.ApplicantClaims;

/**
 * Maps a parsed JWT (or an inbound {@code Applicant-Context} payload) into the claim shape
 * a route's context map needs. The OSS default in {@code -core} understands only standard
 * OIDC claims; a country overrides this bean to add its own certificate/claims shape.
 */
public interface ApplicantClaimsResolver {

  /**
   * @param rawClaims decoded JWT claims or decoded {@code Applicant-Context} payload, as a
   *                   generic map (avoids forcing every country onto one claims DTO shape)
   * @return {@code keycloakId} plus whatever identity claims this installation's raw claims
   *     actually carry (AZ: {@code voen}/{@code pin}/{@code documentNumber}; another
   *     installation: a different set entirely), all folded into {@code extraClaims} since
   *     none of them is guaranteed present across installations
   */
  ApplicantClaims resolve(java.util.Map<String, Object> rawClaims);
}
