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

package io.github.zebalu.badidea.chdir.testsupport

import java.nio.charset.StandardCharsets
import java.nio.file.Path

/**
 * Helper to inspect the OS-level current working directory of the running JVM process.
 */
final class OsCwdProbe {

    private OsCwdProbe() {
    }

    /**
     * Reads the current OS-level working directory by spawning a lightweight shell probe.
     *
     * @return the normalized real path of the OS working directory
     */
    static Path readOsWorkingDirectory() {
        boolean isWindows = System.getProperty('os.name', '').toLowerCase(Locale.ROOT).contains('windows')
        Process p = (isWindows ? ['cmd', '/u', '/c', 'cd'] : ['pwd']).execute()
        byte[] bytes = p.inputStream.readAllBytes()
        int exitCode = p.waitFor()
        if (exitCode != 0) {
            throw new IllegalStateException("OS CWD probe exited with code ${exitCode}")
        }
        String raw = new String(bytes, isWindows ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_8)
        Path.of(raw.replace('\uFEFF', '').trim()).toRealPath()
    }
}
