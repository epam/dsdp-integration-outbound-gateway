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
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.S3Object;

class S3RouteProviderTest {

  private static final String YAML = "- route:\n    id: test\n";

  private final S3Client s3Client = mock(S3Client.class);
  private S3RouteProvider provider;

  @BeforeEach
  void setUp() {
    RouteStorageProperties props = new RouteStorageProperties();
    props.setEndpoint("http://localhost:9000");
    props.setBucket("test-bucket");
    provider = new S3RouteProvider(props, s3Client);
  }

  @Test
  void loadsYamlObjectsUnderEachPrefixKeyedByFileName() {
    listing("registries/", false, null, "registries/my-card.yaml");
    listing("services/", false, null, "services/application.yaml");
    objectContent(YAML);

    provider.loadRoutes();

    assertThat(provider.getRegistryRoutes()).containsOnlyKeys("my-card.yaml");
    assertThat(provider.getServiceRoutes()).containsOnlyKeys("application.yaml");
    assertThat(provider.getRegistryRoutes().get("my-card.yaml")).isEqualTo(YAML);
  }

  @Test
  void skipsDirectoriesAndNonYamlObjects() {
    listing("registries/", false, null, "registries/", "registries/readme.txt", "registries/sub/");
    listing("services/", false, null);

    provider.loadRoutes();

    assertThat(provider.getRegistryRoutes()).isEmpty();
    assertThat(provider.getServiceRoutes()).isEmpty();
  }

  @Test
  void followsContinuationTokensAcrossPages() {
    when(s3Client.listObjectsV2(Mockito.<ListObjectsV2Request>argThat(
        r -> r != null && "registries/".equals(r.prefix()) && r.continuationToken() == null)))
        .thenReturn(page(true, "next", "registries/a.yaml"));
    when(s3Client.listObjectsV2(Mockito.<ListObjectsV2Request>argThat(
        r -> r != null && "registries/".equals(r.prefix()) && "next".equals(r.continuationToken()))))
        .thenReturn(page(false, null, "registries/b.yaml"));
    listing("services/", false, null);
    objectContent(YAML);

    provider.loadRoutes();

    assertThat(provider.getRegistryRoutes()).containsOnlyKeys("a.yaml", "b.yaml");
  }

  @Test
  void anObjectThatCannotBeReadIsSkippedAndTheOthersStillLoad() {
    listing("registries/", false, null, "registries/broken.yaml", "registries/good.yaml");
    listing("services/", false, null);
    when(s3Client.getObject(any(GetObjectRequest.class))).thenAnswer(invocation -> {
      GetObjectRequest request = invocation.getArgument(0);
      if (request.key().endsWith("broken.yaml")) {
        throw new IllegalStateException("Connection reset");
      }
      return stream(YAML);
    });

    assertThatCode(provider::loadRoutes).doesNotThrowAnyException();

    assertThat(provider.getRegistryRoutes()).containsOnlyKeys("good.yaml");
  }

  @Test
  void aPrefixThatCannotBeListedDoesNotStopTheOtherOne() {
    when(s3Client.listObjectsV2(Mockito.<ListObjectsV2Request>argThat(
        r -> r != null && "registries/".equals(r.prefix()))))
        .thenThrow(new IllegalStateException("Access denied"));
    listing("services/", false, null, "services/application.yaml");
    objectContent(YAML);

    assertThatCode(provider::loadRoutes).doesNotThrowAnyException();

    assertThat(provider.getRegistryRoutes()).isEmpty();
    assertThat(provider.getServiceRoutes()).containsOnlyKeys("application.yaml");
  }

  @Test
  void listsTheConfiguredBucketAndPrefix() {
    listing("registries/", false, null);
    listing("services/", false, null);

    provider.loadRoutes();

    ArgumentCaptor<ListObjectsV2Request> captor = ArgumentCaptor.forClass(ListObjectsV2Request.class);
    Mockito.verify(s3Client, Mockito.times(2)).listObjectsV2(captor.capture());
    assertThat(captor.getAllValues()).extracting(ListObjectsV2Request::bucket)
        .containsOnly("test-bucket");
    assertThat(captor.getAllValues()).extracting(ListObjectsV2Request::prefix)
        .containsExactlyInAnyOrder("registries/", "services/");
  }

  @Test
  void exposedRouteMapsAreReadOnly() {
    Map<String, String> routes = provider.getRegistryRoutes();
    assertThat(List.of(routes, provider.getServiceRoutes())).allSatisfy(map ->
        assertThatCode(() -> map.put("x.yaml", "y")).isInstanceOf(UnsupportedOperationException.class));
  }

  private void listing(String prefix, boolean truncated, String token, String... keys) {
    when(s3Client.listObjectsV2(Mockito.<ListObjectsV2Request>argThat(
        r -> r != null && prefix.equals(r.prefix()))))
        .thenReturn(page(truncated, token, keys));
  }

  private static ListObjectsV2Response page(boolean truncated, String token, String... keys) {
    return ListObjectsV2Response.builder()
        .contents(java.util.Arrays.stream(keys).map(k -> S3Object.builder().key(k).build()).toList())
        .isTruncated(truncated)
        .nextContinuationToken(token)
        .build();
  }

  private void objectContent(String content) {
    when(s3Client.getObject(any(GetObjectRequest.class))).thenAnswer(i -> stream(content));
  }

  private static ResponseInputStream<GetObjectResponse> stream(String content) {
    return new ResponseInputStream<>(GetObjectResponse.builder().build(),
        AbortableInputStream.create(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8))));
  }
}
