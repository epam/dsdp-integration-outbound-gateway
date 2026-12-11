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

package com.epam.digital.data.platform.gateway.outbound.error;

import lombok.extern.slf4j.Slf4j;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteConfigurationBuilder;
import org.apache.camel.component.direct.DirectConsumerNotAvailableException;
import org.apache.camel.support.processor.PredicateValidationException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Error handling for every route, YAML-loaded ones included, via a global Camel route
 * configuration -- no per-file {@code onException} blocks needed.
 *
 * <ul>
 *   <li>{@link DirectConsumerNotAvailableException} -> 404</li>
 *   <li>{@link PredicateValidationException} (a route's {@code validate}) -> 400</li>
 *   <li>anything else -> the backend status ({@link StatusCodeResolver}) or 500</li>
 * </ul>
 *
 * Bodies are {@link GatewayErrorDto} JSON; stack traces go to the log only.
 */
@Component
@Slf4j
public class SharedExceptionHandler extends RouteConfigurationBuilder {

  private final ObjectMapper objectMapper;

  public SharedExceptionHandler(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  public void configuration() {
    routeConfiguration()
        .onException(DirectConsumerNotAvailableException.class)
          .handled(true)
          .process(exchange -> {
            log.warn("Route not found [key={}]",
                exchange.getProperty("registryKey", "unknown", String.class));
            respond(exchange, 404);
          })
        .end();

    routeConfiguration()
        .onException(PredicateValidationException.class)
          .handled(true)
          .process(exchange -> {
            Exception cause = exchange.getProperty(Exchange.EXCEPTION_CAUGHT, Exception.class);
            log.warn("Validation failed [key={}]: {}",
                exchange.getProperty("registryKey", "unknown", String.class),
                cause != null ? cause.getMessage() : "validation failed");
            respond(exchange, 400);
          })
        .end();

    routeConfiguration()
        .onException(Exception.class)
          .handled(true)
          .process(exchange -> exchange.getMessage()
              .removeHeaders("*", Exchange.HTTP_RESPONSE_CODE, Exchange.CONTENT_TYPE))
          .process(new StatusCodeResolver())
          .setHeader(Exchange.CONTENT_TYPE, constant(MediaType.APPLICATION_JSON_VALUE))
          .setProperty("svcError", simple("${exception.message}"))
          .process(new ExceptionResponseProcessor(objectMapper))
        .end();
  }

  private void respond(Exchange exchange, int status) {
    exchange.getMessage().removeHeaders("*", Exchange.HTTP_RESPONSE_CODE, Exchange.CONTENT_TYPE);
    exchange.getMessage().setHeader(Exchange.HTTP_RESPONSE_CODE, status);
    exchange.getMessage().setHeader(Exchange.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
    exchange.getMessage().setBody(ExceptionResponseProcessor.buildErrorBody(objectMapper, status));
  }
}
