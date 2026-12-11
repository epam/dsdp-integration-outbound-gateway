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

package com.epam.digital.data.platform.gateway.outbound.context;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExternalContextDocumentTest {

  @Test
  void gettersReflectWhatWasSet() {
    ExternalContextDocument doc = new ExternalContextDocument();
    Instant now = Instant.now();

    doc.setContextId("ctx-1");
    doc.setSystemId("system-1");
    doc.setVariables(Map.of("k", "v"));
    doc.setCreatedAt(now);
    doc.setUpdatedAt(now);

    assertThat(doc.getContextId()).isEqualTo("ctx-1");
    assertThat(doc.getSystemId()).isEqualTo("system-1");
    assertThat(doc.getVariables()).containsEntry("k", "v");
    assertThat(doc.getCreatedAt()).isEqualTo(now);
    assertThat(doc.getUpdatedAt()).isEqualTo(now);
  }

  @Test
  void variablesDefaultToAnEmptyMapAndPutVariableMutatesIt() {
    ExternalContextDocument doc = new ExternalContextDocument();

    assertThat(doc.getVariables()).isEmpty();
    doc.putVariable("added", "value");
    assertThat(doc.getVariables()).containsEntry("added", "value");
  }

  @Test
  void getVariablesReturnsADefensiveCopy() {
    ExternalContextDocument doc = new ExternalContextDocument();
    doc.putVariable("k", "v");

    doc.getVariables().put("mutatedOnTheCopyOnly", "x");

    assertThat(doc.getVariables()).containsOnlyKeys("k");
  }
}
