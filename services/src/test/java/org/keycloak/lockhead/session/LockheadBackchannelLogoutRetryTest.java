/*
 * Copyright 2026 Red Hat, Inc. and/or its affiliates
 * and other contributors as indicated by the @author tags.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.keycloak.lockhead.session;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

public class LockheadBackchannelLogoutRetryTest {

    @Test
    public void defaultDelaysAreTenThirtyNinetySeconds() {
        assertThat(LockheadBackchannelLogoutRetry.parseDelays(null), is(List.of(10, 30, 90)));
        assertThat(LockheadBackchannelLogoutRetry.parseDelays(" "), is(List.of(10, 30, 90)));
    }

    @Test
    public void configuredDelaysSkipInvalidValues() {
        assertThat(LockheadBackchannelLogoutRetry.parseDelays("1, x, -2,5"), is(List.of(1, 5)));
    }
}
