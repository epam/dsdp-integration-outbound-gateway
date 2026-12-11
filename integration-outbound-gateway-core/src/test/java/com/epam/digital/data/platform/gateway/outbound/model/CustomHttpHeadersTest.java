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

package com.epam.digital.data.platform.gateway.outbound.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;

class CustomHttpHeadersTest {

  @Test
  void exposesTheExpectedHeaderNames() {
    assertThat(CustomHttpHeaders.X_ACCESS_TOKEN).isEqualTo("X-Access-Token");
    assertThat(CustomHttpHeaders.X_BRIDGE_AUTHORIZATION).isEqualTo("X-Bridge-Authorization");
    assertThat(CustomHttpHeaders.APPLICANT_CONTEXT).isEqualTo("Applicant-Context");
  }

  @Test
  void isNotMeantToBeInstantiated() throws Exception {
    Constructor<CustomHttpHeaders> constructor = CustomHttpHeaders.class.getDeclaredConstructor();
    assertThat(Modifier.isPrivate(constructor.getModifiers())).isTrue();
    constructor.setAccessible(true);
    assertThat(constructor.newInstance()).isNotNull();
  }
}
