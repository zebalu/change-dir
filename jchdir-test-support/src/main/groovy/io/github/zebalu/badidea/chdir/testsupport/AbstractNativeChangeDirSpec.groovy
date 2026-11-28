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

import io.github.zebalu.badidea.chdir.ChangeDir
import org.junit.jupiter.api.Test

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

import static org.junit.jupiter.api.Assertions.assertAll
import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertTrue

/**
 * Shared JUnit 6 specification for native {@link io.github.zebalu.badidea.chdir.NativeChangeDir} implementations.
 */
abstract class AbstractNativeChangeDirSpec {

    /**
     * Returns a human-readable label for the native provider under test.
     *
     * @return provider label (e.g. {@code "FFM"}, {@code "JNA"}, {@code "JNI"})
     */
    protected abstract String providerLabel()

    @Test
    void 'reports native support as active'() {
        assertTrue(
            ChangeDir.instance.hasNativeSupport(),
            "${providerLabel()} module should activate ChangeDir.hasNativeSupport()"
        )
    }

    @Test
    void 'changes both Java and OS working directory'() {
        Path originalDir = OsCwdProbe.readOsWorkingDirectory()
        Path tempDir = Files.createTempDirectory("jchdir-${providerLabel().toLowerCase(Locale.ROOT)}-")
        Path other = Files.createDirectory(tempDir.resolve('other'))
        Path otherReal = other.toRealPath()

        try {
            ChangeDir.instance.changeDir(other)
            boolean appleCreated = new File('apple.txt').createNewFile()
            Files.writeString(Path.of('pear.txt'), 'pear', StandardCharsets.UTF_8)

            assertAll(
                {
                    assertTrue(
                        appleCreated,
                        "new File('apple.txt').createNewFile() should succeed after ${providerLabel()} chdir to ${other.toAbsolutePath()}"
                    )
                },
                {
                    assertTrue(
                        Files.exists(other.resolve('apple.txt')),
                        "apple.txt should have been created inside ${other.toAbsolutePath()}"
                    )
                },
                {
                    assertTrue(
                        Files.exists(other.resolve('pear.txt')),
                        "pear.txt should have been created inside ${other.toAbsolutePath()}"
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
                        otherReal,
                        OsCwdProbe.readOsWorkingDirectory(),
                        "${providerLabel()} native implementation should change OS-level working directory to ${otherReal}"
                    )
                }
            )
        } finally {
            ChangeDir.instance.changeDir(originalDir)
            tempDir.toFile().deleteDir()
        }
    }

    @Test
    void 'changes OS working directory to Unicode path'() {
        Path originalDir = OsCwdProbe.readOsWorkingDirectory()
        Path tempDir = Files.createTempDirectory("jchdir-${providerLabel().toLowerCase(Locale.ROOT)}-unicode-")
        Path unicodeDir = Files.createDirectory(tempDir.resolve('árvíztűrő_tükörfúrógép'))
        Path unicodeReal = unicodeDir.toRealPath()

        try {
            ChangeDir.instance.changeDir(unicodeDir)
            boolean appleCreated = new File('apple.txt').createNewFile()
            Files.writeString(Path.of('pear.txt'), 'pear', StandardCharsets.UTF_8)

            assertAll(
                {
                    assertTrue(
                        appleCreated,
                        "new File('apple.txt').createNewFile() should succeed after ${providerLabel()} chdir to Unicode path ${unicodeDir.toAbsolutePath()}"
                    )
                },
                {
                    assertTrue(
                        Files.exists(unicodeDir.resolve('apple.txt')),
                        "apple.txt should have been created inside Unicode directory ${unicodeDir.toAbsolutePath()}"
                    )
                },
                {
                    assertTrue(
                        Files.exists(unicodeDir.resolve('pear.txt')),
                        "pear.txt should have been created inside Unicode directory ${unicodeDir.toAbsolutePath()}"
                    )
                },
                {
                    assertEquals(
                        unicodeReal,
                        OsCwdProbe.readOsWorkingDirectory(),
                        "${providerLabel()} native implementation should change OS-level working directory to Unicode path ${unicodeReal}"
                    )
                }
            )
        } finally {
            ChangeDir.instance.changeDir(originalDir)
            tempDir.toFile().deleteDir()
        }
    }
}
