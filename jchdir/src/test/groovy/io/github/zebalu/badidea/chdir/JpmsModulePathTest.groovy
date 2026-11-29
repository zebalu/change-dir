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

import org.junit.jupiter.api.Test

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertTrue

class JpmsModulePathTest {

    @Test
    void 'works on real JPMS module-path with add-opens'() {
        Path tempDir = Files.createTempDirectory('jchdir-jpms-')
        Path targetDir = Files.createDirectory(tempDir.resolve('target')).toRealPath()
        Path probeSource = tempDir.resolve('JpmsProbe.java')

        Files.writeString(probeSource, '''
            import io.github.zebalu.badidea.chdir.ChangeDir;
            import java.io.File;
            import java.nio.file.Path;

            public class JpmsProbe {
                public static void main(String[] args) throws Exception {
                    Module mod = ChangeDir.class.getModule();
                    if (!mod.isNamed() || !"change.dir.jchdir.main".equals(mod.getName())) {
                        throw new AssertionError("Unexpected module: " + mod);
                    }
                    Path expected = Path.of(args[0]).toRealPath();
                    ChangeDir cd = ChangeDir.getInstance();
                    cd.changeDir(expected);
                    if (!Path.of(cd.getCWD()).toRealPath().equals(expected)) {
                        throw new AssertionError("CWD mismatch: " + cd.getCWD());
                    }
                    if (!Path.of(new File("probe.txt").getAbsolutePath()).getParent().toRealPath().equals(expected)) {
                        throw new AssertionError("File resolution mismatch");
                    }
                    if (!Path.of("probe.txt").toAbsolutePath().getParent().toRealPath().equals(expected)) {
                        throw new AssertionError("Path resolution mismatch");
                    }
                    System.out.println("JPMS_OK");
                }
            }
        '''.stripIndent(), StandardCharsets.UTF_8)

        try {
            Path modulePath = Path.of(ChangeDir.class.protectionDomain.codeSource.location.toURI())
            boolean isWindows = System.getProperty('os.name', '').toLowerCase(Locale.ROOT).contains('windows')
            Path javaBin = Path.of(System.getProperty('java.home'), 'bin', isWindows ? 'java.exe' : 'java')

            List<String> command = [
                javaBin.toString(),
                '--module-path', modulePath.toString(),
                '--add-modules', 'change.dir.jchdir.main',
                '--add-opens', 'java.base/java.io=change.dir.jchdir.main',
                '--add-opens', 'java.base/sun.nio.fs=change.dir.jchdir.main'
            ]
            if (Runtime.version().feature() >= 26) {
                command.add('--enable-final-field-mutation=change.dir.jchdir.main')
            }
            command.addAll([probeSource.toString(), targetDir.toString()])

            Process process = new ProcessBuilder(command).redirectErrorStream(true).start()

            String output = new String(process.inputStream.readAllBytes(), StandardCharsets.UTF_8)
            int exitCode = process.waitFor()
            assertEquals(0, exitCode, "JPMS child process failed with exitCode=${exitCode}:\n${output}")
            assertTrue(output.contains('JPMS_OK'), "Expected JPMS_OK in output:\n${output}")
        } finally {
            tempDir.toFile().deleteDir()
        }
    }
}
