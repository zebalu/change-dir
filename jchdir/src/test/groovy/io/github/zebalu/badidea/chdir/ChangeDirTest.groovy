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

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

import static org.junit.jupiter.api.Assertions.assertThrows

@ForkedJvm(jvmArgs = [
    '--add-opens', 'java.base/java.io=ALL-UNNAMED',
    '--add-opens', 'java.base/sun.nio.fs=ALL-UNNAMED'
])
class ChangeDirTest {

    @Test
    void 'changes Java working directory without changing OS CWD when no native module is present'() {
        Path originalOsCwd = readOsWorkingDirectory()
        Path tempDir = Files.createTempDirectory('jchdir-test-')
        Path other = Files.createDirectory(tempDir.resolve('other'))
        Path otherReal = other.toRealPath()

        try {
            ChangeDir.instance.changeDir(other)

            Files.writeString(Path.of('pear.txt'), 'pear', StandardCharsets.UTF_8)

            assert Files.exists(other.resolve('pear.txt'))
            assert Path.of(new File('apple.txt').absolutePath).normalize() == otherReal.resolve('apple.txt')
            assert Path.of(System.getProperty('user.dir')).toRealPath() == otherReal
            assert Path.of(ChangeDir.instance.getCWD()).toRealPath() == otherReal
            assert readOsWorkingDirectory() == originalOsCwd
        } finally {
            tempDir.toFile().deleteDir()
        }
    }

    @Test
    void 'supports relative path navigation'() {
        Path tempDir = Files.createTempDirectory('jchdir-rel-')
        Path subA = Files.createDirectory(tempDir.resolve('a'))
        Path subB = Files.createDirectory(tempDir.resolve('b'))
        Path subBReal = subB.toRealPath()

        try {
            ChangeDir.instance.changeDir(subA)
            ChangeDir.instance.changeDir('../b')

            Files.writeString(Path.of('pear.txt'), 'pear', StandardCharsets.UTF_8)

            assert Files.exists(subB.resolve('pear.txt'))
            assert Path.of(ChangeDir.instance.getCWD()).toRealPath() == subBReal
        } finally {
            tempDir.toFile().deleteDir()
        }
    }

    @Test
    void 'supports Unicode directory names'() {
        Path tempDir = Files.createTempDirectory('jchdir-unicode-')
        Path unicodeDir = Files.createDirectory(tempDir.resolve('árvíztűrő_tükörfúrógép'))
        Path unicodeReal = unicodeDir.toRealPath()

        try {
            ChangeDir.instance.changeDir(unicodeDir)

            Files.writeString(Path.of('pear.txt'), 'pear', StandardCharsets.UTF_8)

            assert Files.exists(unicodeDir.resolve('pear.txt'))
            assert Path.of(new File('apple.txt').absolutePath).normalize() == unicodeReal.resolve('apple.txt')
            assert Path.of(System.getProperty('user.dir')).toRealPath() == unicodeReal
            assert Path.of(ChangeDir.instance.getCWD()).toRealPath() == unicodeReal
        } finally {
            tempDir.toFile().deleteDir()
        }
    }

    @Test
    void 'rejects non-existent directory'() {
        Path tempDir = Files.createTempDirectory('jchdir-missing-')
        try {
            assertThrows(IllegalArgumentException) {
                ChangeDir.instance.changeDir(tempDir.resolve('does-not-exist'))
            }
        } finally {
            tempDir.toFile().deleteDir()
        }
    }

    @Test
    void 'rejects regular file'() {
        Path tempDir = Files.createTempDirectory('jchdir-file-')
        Path regularFile = Files.writeString(tempDir.resolve('regular.txt'), 'hi')
        try {
            assertThrows(IllegalArgumentException) {
                ChangeDir.instance.changeDir(regularFile)
            }
        } finally {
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
