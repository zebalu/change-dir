/*
Copyright 2025 Balázs Zaicsek

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
 */

package io.github.zebalu.badidea.chdir

import groovy.junit6.plugin.ForkedJvm
import org.junit.jupiter.api.Test

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertSame
import static org.junit.jupiter.api.Assertions.assertThrows
import static org.junit.jupiter.api.Assertions.assertTrue

@ForkedJvm(jvmArgs = [
    '-Duser.home=build/tmp/jchdir-config-test-home'
])
class ChdirConfigTest {

    @Test
    void 'allows single customization via getInstanceWithConfig and rejects subsequent config calls with stack trace'() {
        ChdirConfig configured = ChdirConfig.getInstanceWithConfig { Properties props ->
            props.setProperty(ChdirConfig.PROPS_LOG_LEVEL, 'INFO')
            props.setProperty(ChdirConfig.PROPS_FAIR_LOCK, 'true')
        }

        assertEquals(System.Logger.Level.INFO, configured.logLevel())
        assertTrue(configured.fairLock())
        assertSame(configured, ChdirConfig.getInstance())

        IllegalStateException error = assertThrows(
            IllegalStateException,
            { ChdirConfig.getInstanceWithConfig { Properties props -> } }
        )
        assertTrue(
            error.message.contains('ChdirConfigTest'),
            "Exception message should include initialization stack trace, got: ${error.message}"
        )
    }
}
