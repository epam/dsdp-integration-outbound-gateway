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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MongoExternalContextStoreTest {

  private final ExternalContextRepository repository = mock(ExternalContextRepository.class);
  private MongoExternalContextStore store;

  @BeforeEach
  void setUp() {
    store = new MongoExternalContextStore(repository);
  }

  @Test
  void setVariableCreatesANewDocumentWhenNoneExists() {
    when(repository.findById("ctx-1")).thenReturn(Optional.empty());
    when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    store.setVariable("ctx-1", "applicationId", "APP-1");

    var captor = org.mockito.ArgumentCaptor.forClass(ExternalContextDocument.class);
    verify(repository).save(captor.capture());
    assertThat(captor.getValue().getContextId()).isEqualTo("ctx-1");
    assertThat(captor.getValue().getVariables()).containsEntry("applicationId", "APP-1");
    assertThat(captor.getValue().getCreatedAt()).isNotNull();
    assertThat(captor.getValue().getUpdatedAt()).isNotNull();
  }

  @Test
  void setVariableMergesIntoAnExistingDocument() {
    ExternalContextDocument existing = new ExternalContextDocument();
    existing.setContextId("ctx-1");
    existing.putVariable("existing", "value");
    when(repository.findById("ctx-1")).thenReturn(Optional.of(existing));
    when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    store.setVariable("ctx-1", "applicationId", "APP-1");

    assertThat(existing.getVariables()).containsEntry("existing", "value").containsEntry("applicationId", "APP-1");
  }

  @Test
  void setVariableWithExpirationDelegatesToPlainSetVariable() {
    when(repository.findById("ctx-1")).thenReturn(Optional.empty());
    when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    store.setVariable("ctx-1", "applicationId", "APP-1", Duration.ofMinutes(5));

    var captor = org.mockito.ArgumentCaptor.forClass(ExternalContextDocument.class);
    verify(repository).save(captor.capture());
    assertThat(captor.getValue().getVariables()).containsEntry("applicationId", "APP-1");
  }

  @Test
  void getVariableReturnsEmptyWhenContextMissing() {
    when(repository.findById("ctx-1")).thenReturn(Optional.empty());

    assertThat(store.getVariable("ctx-1", "applicationId", String.class)).isEmpty();
  }

  @Test
  void getVariableReturnsEmptyWhenTypeDoesNotMatch() {
    ExternalContextDocument existing = new ExternalContextDocument();
    existing.putVariable("applicationId", 123);
    when(repository.findById("ctx-1")).thenReturn(Optional.of(existing));

    assertThat(store.getVariable("ctx-1", "applicationId", String.class)).isEmpty();
  }

  @Test
  void getVariableReturnsValueWhenTypeMatches() {
    ExternalContextDocument existing = new ExternalContextDocument();
    existing.putVariable("applicationId", "APP-1");
    when(repository.findById("ctx-1")).thenReturn(Optional.of(existing));

    assertThat(store.getVariable("ctx-1", "applicationId", String.class)).contains("APP-1");
  }

  @Test
  void getAllVariablesReturnsEmptyMapWhenContextMissing() {
    when(repository.findById("ctx-1")).thenReturn(Optional.empty());

    assertThat(store.getAllVariables("ctx-1")).isEmpty();
  }

  @Test
  void getAllVariablesStringifiesValues() {
    ExternalContextDocument existing = new ExternalContextDocument();
    existing.putVariable("applicationId", 123);
    when(repository.findById("ctx-1")).thenReturn(Optional.of(existing));

    assertThat(store.getAllVariables("ctx-1")).containsEntry("applicationId", "123");
  }

  @Test
  void deleteVariableRemovesAndSavesWhenPresent() {
    ExternalContextDocument existing = new ExternalContextDocument();
    existing.putVariable("applicationId", "APP-1");
    when(repository.findById("ctx-1")).thenReturn(Optional.of(existing));

    boolean removed = store.deleteVariable("ctx-1", "applicationId");

    assertThat(removed).isTrue();
    verify(repository).save(existing);
  }

  @Test
  void deleteVariableReturnsFalseWhenAbsent() {
    ExternalContextDocument existing = new ExternalContextDocument();
    when(repository.findById("ctx-1")).thenReturn(Optional.of(existing));

    boolean removed = store.deleteVariable("ctx-1", "missing");

    assertThat(removed).isFalse();
    verify(repository, never()).save(any());
  }

  @Test
  void deleteVariableReturnsFalseWhenContextMissing() {
    when(repository.findById("ctx-1")).thenReturn(Optional.empty());

    assertThat(store.deleteVariable("ctx-1", "applicationId")).isFalse();
  }

  @Test
  void deleteContextDeletesWhenExists() {
    when(repository.existsById("ctx-1")).thenReturn(true);

    assertThat(store.deleteContext("ctx-1")).isTrue();
    verify(repository).deleteById("ctx-1");
  }

  @Test
  void deleteContextReturnsFalseWhenAbsent() {
    when(repository.existsById("ctx-1")).thenReturn(false);

    assertThat(store.deleteContext("ctx-1")).isFalse();
  }

  @Test
  void contextExistsDelegatesToRepository() {
    when(repository.existsById("ctx-1")).thenReturn(true);

    assertThat(store.contextExists("ctx-1")).isTrue();
  }
}
