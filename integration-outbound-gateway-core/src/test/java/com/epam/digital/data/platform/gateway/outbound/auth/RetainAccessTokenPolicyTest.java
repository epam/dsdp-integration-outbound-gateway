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

package com.epam.digital.data.platform.gateway.outbound.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.camel.Exchange;
import org.apache.camel.impl.DefaultCamelContext;
import org.apache.camel.support.DefaultExchange;
import org.junit.jupiter.api.Test;

class RetainAccessTokenPolicyTest {

  @Test
  void retainsTokenAsExchangeVariable() {
    Exchange exchange = new DefaultExchange(new DefaultCamelContext());

    new RetainAccessTokenPolicy().apply(exchange, "the-token");

    assertThat(exchange.getVariable(RetainAccessTokenPolicy.ACCESS_TOKEN_VARIABLE))
        .isEqualTo("the-token");
  }
}
