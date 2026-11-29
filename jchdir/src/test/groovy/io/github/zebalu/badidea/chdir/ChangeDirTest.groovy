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
import io.github.zebalu.badidea.chdir.testsupport.OsCwdProbe
import org.junit.jupiter.api.Test

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

import static org.junit.jupiter.api.Assertions.assertAll
import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
import static org.junit.jupiter.api.Assertions.assertThrows
import static org.junit.jupiter.api.Assertions.assertTrue

@ForkedJvm(jvmArgs = [
    '--add-opens', 'java.base/java.io=ALL-UNNAMED',
    '--add-opens', 'java.base/sun.nio.fs=ALL-UNNAMED',
    '--enable-final-field-mutation=ALL-UNNAMED'
])
class ChangeDirTest {

    @Test
    void 'reports no native support in core module'() {
        assertFalse(
            ChangeDir.instance.hasNativeSupport(),
            'Core jchdir module without native providers should return hasNativeSupport() == false'
        )
    }

    @Test
    void 'rejects null arguments'() {
        assertAll(
            { assertThrows(NullPointerException, { ChangeDir.instance.changeDir((String) null) }) },
            { assertThrows(NullPointerException, { ChangeDir.instance.changeDir((File) null) }) },
            { assertThrows(NullPointerException, { ChangeDir.instance.changeDir((Path) null) }) }
        )
    }

    @Test
    void 'changes Java working directory without changing OS CWD when no native module is present'() {
        Path originalOsCwd = OsCwdProbe.readOsWorkingDirectory()
        Path tempDir = Files.createTempDirectory('jchdir-test-')
        Path other = Files.createDirectory(tempDir.resolve('other'))
        Path otherReal = other.toRealPath()

        try {
            ChangeDir.instance.changeDir(other)
            Files.writeString(Path.of('pear.txt'), 'pear', StandardCharsets.UTF_8)

            assertAll(
                {
                    assertTrue(
                        Files.exists(other.resolve('pear.txt')),
                        "pear.txt should have been created via NIO Path inside ${other.toAbsolutePath()}"
                    )
                },
                {
                    assertEquals(
                        otherReal.resolve('apple.txt'),
                        Path.of(new File('apple.txt').absolutePath).normalize(),
                        "Relative File('apple.txt') should resolve inside ${otherReal}"
                    )
                },
                {
                    assertEquals(
                        otherReal,
                        Path.of(System.getProperty('user.dir')).toRealPath(),
                        "System property 'user.dir' should point to ${otherReal}"
                    )
                },
                {
                    assertEquals(
                        otherReal,
                        Path.of(ChangeDir.instance.getCWD()).toRealPath(),
                        "ChangeDir.getCWD() should return ${otherReal}"
                    )
                },
                {
                    assertEquals(
                        originalOsCwd,
                        OsCwdProbe.readOsWorkingDirectory(),
                        "Without a native module, OS-level working directory should remain ${originalOsCwd}"
                    )
                }
            )
        } finally {
            tempDir.toFile().deleteDir()
        }
    }

    @Test
    void 'supports relative path navigation via String, File, and Path'() {
        Path tempDir = Files.createTempDirectory('jchdir-rel-')
        Path subA = Files.createDirectory(tempDir.resolve('a'))
        Path subB = Files.createDirectory(tempDir.resolve('b'))
        Path subC = Files.createDirectory(tempDir.resolve('c'))
        Path subBReal = subB.toRealPath()
        Path subCReal = subC.toRealPath()

        try {
            ChangeDir.instance.changeDir(subA)
            ChangeDir.instance.changeDir('../b')
            Files.writeString(Path.of('pear.txt'), 'pear', StandardCharsets.UTF_8)

            assertAll(
                {
                    assertTrue(
                        Files.exists(subB.resolve('pear.txt')),
                        "pear.txt should have been created inside ${subB.toAbsolutePath()} after navigating to '../b'"
                    )
                },
                {
                    assertEquals(
                        subBReal,
                        Path.of(ChangeDir.instance.getCWD()).toRealPath(),
                        "ChangeDir.getCWD() should resolve '../b' to ${subBReal}"
                    )
                }
            )

            ChangeDir.instance.changeDir(new File('../c'))
            assertEquals(
                subCReal,
                Path.of(ChangeDir.instance.getCWD()).toRealPath(),
                "ChangeDir.changeDir(File) should resolve relative '../c' to ${subCReal}"
            )

            ChangeDir.instance.changeDir(Path.of('../b'))
            assertEquals(
                subBReal,
                Path.of(ChangeDir.instance.getCWD()).toRealPath(),
                "ChangeDir.changeDir(Path) should resolve relative '../b' to ${subBReal}"
            )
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

            assertAll(
                {
                    assertTrue(
                        Files.exists(unicodeDir.resolve('pear.txt')),
                        "pear.txt should have been created inside Unicode directory ${unicodeDir.toAbsolutePath()}"
                    )
                },
                {
                    assertEquals(
                        unicodeReal.resolve('apple.txt'),
                        Path.of(new File('apple.txt').absolutePath).normalize(),
                        "Relative File('apple.txt') should resolve inside Unicode directory ${unicodeReal}"
                    )
                },
                {
                    assertEquals(
                        unicodeReal,
                        Path.of(System.getProperty('user.dir')).toRealPath(),
                        "System property 'user.dir' should point to Unicode directory ${unicodeReal}"
                    )
                },
                {
                    assertEquals(
                        unicodeReal,
                        Path.of(ChangeDir.instance.getCWD()).toRealPath(),
                        "ChangeDir.getCWD() should return Unicode directory ${unicodeReal}"
                    )
                }
            )
        } finally {
            tempDir.toFile().deleteDir()
        }
    }

    @Test
    void 'rejects non-existent directory'() {
        Path tempDir = Files.createTempDirectory('jchdir-missing-')
        Path missing = tempDir.resolve('does-not-exist')
        try {
            assertThrows(
                IllegalArgumentException,
                { ChangeDir.instance.changeDir(missing) },
                "changeDir should throw IllegalArgumentException for non-existent directory ${missing.toAbsolutePath()}"
            )
        } finally {
            tempDir.toFile().deleteDir()
        }
    }

    @Test
    void 'rejects regular file'() {
        Path tempDir = Files.createTempDirectory('jchdir-file-')
        Path regularFile = Files.writeString(tempDir.resolve('regular.txt'), 'hi')
        try {
            assertThrows(
                IllegalArgumentException,
                { ChangeDir.instance.changeDir(regularFile) },
                "changeDir should throw IllegalArgumentException for regular file ${regularFile.toAbsolutePath()}"
            )
        } finally {
            tempDir.toFile().deleteDir()
        }
    }
}
