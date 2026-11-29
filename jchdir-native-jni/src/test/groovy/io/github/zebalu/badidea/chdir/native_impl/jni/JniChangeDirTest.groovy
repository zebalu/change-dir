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

package io.github.zebalu.badidea.chdir.native_impl.jni

import groovy.junit6.plugin.ForkedJvm
import io.github.zebalu.badidea.chdir.ChangeDir
import io.github.zebalu.badidea.chdir.testsupport.AbstractNativeChangeDirSpec
import org.junit.jupiter.api.Test

import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertNotNull
import static org.junit.jupiter.api.Assertions.assertTrue

@ForkedJvm(jvmArgs = [
    '--add-opens', 'java.base/java.io=ALL-UNNAMED',
    '--add-opens', 'java.base/sun.nio.fs=ALL-UNNAMED',
    '--enable-native-access=ALL-UNNAMED',
    '--enable-final-field-mutation=ALL-UNNAMED'
])
class JniChangeDirTest extends AbstractNativeChangeDirSpec {

    @Override
    protected String providerLabel() {
        'JNI'
    }

    @Test
    void 'extracts native library into a private jchdir-jni temp directory'() {
        assertTrue(ChangeDir.instance.hasNativeSupport())
        Path extracted = JniNativeChangeDir.getExtractedLibPath()
        assertNotNull(extracted, 'Extracted JNI library path should be recorded')
        assertTrue(Files.isRegularFile(extracted), "Extracted JNI library should exist at ${extracted}")
        Path parent = extracted.parent
        assertNotNull(parent)
        assertTrue(
            parent.fileName.toString().startsWith('jchdir-jni-'),
            "Parent directory ${parent} should start with 'jchdir-jni-'"
        )
        if (FileSystems.default.supportedFileAttributeViews().contains('posix')) {
            Set<PosixFilePermission> perms = Files.getPosixFilePermissions(parent)
            assertEquals(
                EnumSet.of(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE,
                    PosixFilePermission.OWNER_EXECUTE
                ),
                perms,
                "POSIX directory permissions on ${parent} should be rwx------"
            )
        }
    }
}
