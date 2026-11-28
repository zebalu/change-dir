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
import io.github.zebalu.badidea.chdir.ChangeDir
import org.junit.jupiter.api.Test

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

@ForkedJvm(jvmArgs = [
    '--add-opens', 'java.base/java.io=ALL-UNNAMED',
    '--add-opens', 'java.base/sun.nio.fs=ALL-UNNAMED',
    '--enable-native-access=ALL-UNNAMED'
])
class FfmChangeDirTest {

    @Test
    void 'changes both Java and OS working directory'() {
        Path originalDir = readOsWorkingDirectory()
        Path tempDir = Files.createTempDirectory('jchdir-ffm-')
        Path other = Files.createDirectory(tempDir.resolve('other'))
        Path otherReal = other.toRealPath()

        try {
            ChangeDir.instance.changeDir(other)

            assert new File('apple.txt').createNewFile()
            Files.writeString(Path.of('pear.txt'), 'pear', StandardCharsets.UTF_8)

            assert Files.exists(other.resolve('apple.txt'))
            assert Files.exists(other.resolve('pear.txt'))
            assert Path.of(System.getProperty('user.dir')).toRealPath() == otherReal
            assert Path.of(ChangeDir.instance.getCWD()).toRealPath() == otherReal
            assert readOsWorkingDirectory() == otherReal
        } finally {
            ChangeDir.instance.changeDir(originalDir)
            tempDir.toFile().deleteDir()
        }
    }

    @Test
    void 'changes OS working directory to Unicode path'() {
        Path originalDir = readOsWorkingDirectory()
        Path tempDir = Files.createTempDirectory('jchdir-ffm-unicode-')
        Path unicodeDir = Files.createDirectory(tempDir.resolve('árvíztűrő_tükörfúrógép'))
        Path unicodeReal = unicodeDir.toRealPath()

        try {
            ChangeDir.instance.changeDir(unicodeDir)

            assert new File('apple.txt').createNewFile()
            Files.writeString(Path.of('pear.txt'), 'pear', StandardCharsets.UTF_8)

            assert Files.exists(unicodeDir.resolve('apple.txt'))
            assert Files.exists(unicodeDir.resolve('pear.txt'))
            assert readOsWorkingDirectory() == unicodeReal
        } finally {
            ChangeDir.instance.changeDir(originalDir)
            tempDir.toFile().deleteDir()
        }
    }

    private static Path readOsWorkingDirectory() {
        boolean isWindows = System.getProperty('os.name', '').toLowerCase(Locale.ROOT).contains('windows')
        Process p = (isWindows ? ['cmd', '/u', '/c', 'cd'] : ['pwd']).execute()
        byte[] bytes = p.inputStream.readAllBytes()
        assert p.waitFor() == 0
        String raw = new String(bytes, isWindows ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_8)
        Path.of(raw.replace('\uFEFF', '').trim()).toRealPath()
    }
}
