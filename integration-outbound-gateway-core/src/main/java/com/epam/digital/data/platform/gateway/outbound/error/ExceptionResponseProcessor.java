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

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.Exchange;
import org.apache.camel.Processor;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;

/**
 * Builds the client-safe {@link GatewayErrorDto} body of a failed call and logs the full
 * diagnostics (registry key, status, error, stack trace) for operators.
 */
@Slf4j
@RequiredArgsConstructor
public class ExceptionResponseProcessor implements Processor {

  private final ObjectMapper objectMapper;

  @Override
  public void process(Exchange exchange) {
    String key = exchange.getProperty("registryKey", "unknown", String.class);
    Integer statusCode = exchange.getMessage().getHeader(Exchange.HTTP_RESPONSE_CODE, Integer.class);
    Exception cause = exchange.getProperty(Exchange.EXCEPTION_CAUGHT, Exception.class);
    String err = exchange.getProperty("svcError", "unknown error", String.class);

    log.error("Registry call failed [key={}, httpStatus={}, error={}]", key, statusCode, err, cause);

    exchange.getMessage().setBody(buildErrorBody(objectMapper, statusCode));
  }

  public static String resolveErrorCode(Integer statusCode) {
    if (statusCode == null) {
      return ResponseCode.RUNTIME_ERROR;
    }
    return switch (statusCode) {
      case 400 -> ResponseCode.BAD_REQUEST;
      case 401 -> ResponseCode.UNAUTHORIZED;
      case 403 -> ResponseCode.FORBIDDEN;
      case 404 -> ResponseCode.NOT_FOUND;
      case 409 -> ResponseCode.CONFLICT;
      case 422 -> ResponseCode.UNPROCESSABLE_ENTITY;
      case 429 -> ResponseCode.RATE_LIMIT_EXCEEDED;
      case 502 -> ResponseCode.BAD_GATEWAY;
      case 503 -> ResponseCode.SERVICE_UNAVAILABLE;
      default -> ResponseCode.RUNTIME_ERROR;
    };
  }

  /** The standard reason phrase of the status; unknown or null falls back to 500's. */
  public static String resolveErrorMessage(Integer statusCode) {
    HttpStatus status = statusCode == null ? null : HttpStatus.resolve(statusCode);
    return (status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR).getReasonPhrase();
  }

  public static String buildErrorBody(ObjectMapper objectMapper, Integer statusCode) {
    return objectMapper.writeValueAsString(GatewayErrorDto.builder()
        .code(resolveErrorCode(statusCode))
        .message(resolveErrorMessage(statusCode))
        .build());
  }
}
