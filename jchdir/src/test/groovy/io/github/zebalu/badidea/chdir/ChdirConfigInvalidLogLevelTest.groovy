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

import static org.junit.jupiter.api.Assertions.assertThrows
import static org.junit.jupiter.api.Assertions.assertTrue

@ForkedJvm(jvmArgs = [
    '-Duser.home=build/tmp/jchdir-config-invalid-home',
    '-Djchdir.logLevel=NOT_A_VALID_LEVEL'
])
class ChdirConfigInvalidLogLevelTest {

    @Test
    void 'throws descriptive IllegalArgumentException for invalid logLevel'() {
        IllegalArgumentException error = assertThrows(
            IllegalArgumentException,
            { ChdirConfig.getInstance() }
        )
        assertTrue(
            error.message.contains('NOT_A_VALID_LEVEL'),
            "Error message should mention invalid logLevel, got: ${error.message}"
        )
    }
}
