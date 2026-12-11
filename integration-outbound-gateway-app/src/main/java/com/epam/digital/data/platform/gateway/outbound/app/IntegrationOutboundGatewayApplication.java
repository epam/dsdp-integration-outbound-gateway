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

package com.epam.digital.data.platform.gateway.outbound.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Package is {@code com.epam.digital.data.platform.gateway.outbound.app}, a child of
 * {@code ...gateway.outbound} -- required for Spring Boot's component scan to discover
 * {@code -core}'s beans across the jar boundary.
 */
@SpringBootApplication
public class IntegrationOutboundGatewayApplication {

  public static void main(String[] args) {
    SpringApplication.run(IntegrationOutboundGatewayApplication.class, args);
  }
}
