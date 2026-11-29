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

package io.github.zebalu.badidea.chdir.native_impl.ffm

import groovy.junit6.plugin.ForkedJvm
import io.github.zebalu.badidea.chdir.testsupport.AbstractNativeChangeDirSpec

@ForkedJvm(jvmArgs = [
    '--add-opens', 'java.base/java.io=ALL-UNNAMED',
    '--add-opens', 'java.base/sun.nio.fs=ALL-UNNAMED',
    '--enable-native-access=ALL-UNNAMED',
    '--enable-final-field-mutation=ALL-UNNAMED'
])
class FfmChangeDirTest extends AbstractNativeChangeDirSpec {

    @Override
    protected String providerLabel() {
        'FFM'
    }
}
