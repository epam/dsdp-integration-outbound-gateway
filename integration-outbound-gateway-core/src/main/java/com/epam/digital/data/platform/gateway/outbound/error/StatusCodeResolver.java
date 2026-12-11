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

import com.epam.digital.data.platform.gateway.outbound.resilience.ResilientCallRoute;
import org.apache.camel.Exchange;
import org.apache.camel.Processor;
import org.apache.camel.http.base.HttpOperationFailedException;

/**
 * Sets the HTTP status of an error response, in priority order: the {@code backendStatusCode}
 * property (circuit-breaker path), the status of an {@link HttpOperationFailedException} in the
 * cause chain, then 500.
 */
public class StatusCodeResolver implements Processor {

  public static final int DEFAULT_ERROR_STATUS = 500;

  @Override
  public void process(Exchange exchange) {
    Integer code = exchange.getProperty(ResilientCallRoute.BACKEND_STATUS_CODE, Integer.class);
    if (code == null) {
      code = extractStatusCode(exchange.getProperty(Exchange.EXCEPTION_CAUGHT, Exception.class));
    }
    exchange.getMessage().setHeader(Exchange.HTTP_RESPONSE_CODE, code);
  }

  /** The backend HTTP status found in the cause chain, or 500. */
  public static int extractStatusCode(Throwable ex) {
    if (ex == null) {
      return DEFAULT_ERROR_STATUS;
    }
    if (ex instanceof HttpOperationFailedException httpEx) {
      return httpEx.getStatusCode();
    }
    if (ex.getCause() != null && ex.getCause() != ex) {
      return extractStatusCode(ex.getCause());
    }
    return DEFAULT_ERROR_STATUS;
  }
}
