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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

class FileSystemRouteProviderTest {

  @Test
  void loadsYamlFilesFromConfiguredDirectoriesIntoMemory(@TempDir Path tempDir) throws IOException {
    Path registryDir = tempDir.resolve("registries");
    Path servicesDir = tempDir.resolve("services");
    Files.createDirectories(registryDir);
    Files.createDirectories(servicesDir);
    Files.writeString(registryDir.resolve("my-bank-account.yaml"), "route: content-a");
    Files.writeString(registryDir.resolve("ignored.txt"), "not yaml");
    Files.writeString(servicesDir.resolve("orchestration.yaml"), "route: content-b");

    FileSystemRouteProvider provider = new FileSystemRouteProvider();
    ReflectionTestUtils.setField(provider, "registryPath", registryDir.toString());
    ReflectionTestUtils.setField(provider, "servicesPath", servicesDir.toString());

    provider.loadRoutes();

    assertThat(provider.getRegistryRoutes()).containsEntry("my-bank-account.yaml", "route: content-a");
    assertThat(provider.getRegistryRoutes()).doesNotContainKey("ignored.txt");
    assertThat(provider.getServiceRoutes()).containsEntry("orchestration.yaml", "route: content-b");
  }

  @Test
  void missingDirectoriesAreSkippedWithoutError(@TempDir Path tempDir) {
    FileSystemRouteProvider provider = new FileSystemRouteProvider();
    ReflectionTestUtils.setField(provider, "registryPath", tempDir.resolve("does-not-exist").toString());
    ReflectionTestUtils.setField(provider, "servicesPath", tempDir.resolve("also-missing").toString());

    provider.loadRoutes();

    assertThat(provider.getRegistryRoutes()).isEmpty();
    assertThat(provider.getServiceRoutes()).isEmpty();
  }

  @Test
  void aFileWhereADirectoryIsExpectedIsTreatedAsMissing(@TempDir Path tempDir) throws IOException {
    Path notADirectory = tempDir.resolve("registries-is-a-file");
    Files.writeString(notADirectory, "oops");

    FileSystemRouteProvider provider = new FileSystemRouteProvider();
    ReflectionTestUtils.setField(provider, "registryPath", notADirectory.toString());
    ReflectionTestUtils.setField(provider, "servicesPath", tempDir.resolve("missing").toString());

    provider.loadRoutes();

    assertThat(provider.getRegistryRoutes()).isEmpty();
  }
}
