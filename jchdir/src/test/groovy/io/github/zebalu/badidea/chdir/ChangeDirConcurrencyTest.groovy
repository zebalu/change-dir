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

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

import static org.junit.jupiter.api.Assertions.assertAll
import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertTrue

@ForkedJvm(jvmArgs = [
    '--add-opens', 'java.base/java.io=ALL-UNNAMED',
    '--add-opens', 'java.base/sun.nio.fs=ALL-UNNAMED',
    '--enable-final-field-mutation=ALL-UNNAMED'
])
class ChangeDirConcurrencyTest {

    @Test
    void 'handles concurrent changeDir and getCWD calls consistently'() {
        Path tempDir = Files.createTempDirectory('jchdir-conc-')
        List<Path> dirs = (0..<10).collect { Files.createDirectory(tempDir.resolve("dir-${it}")) }
        Path finalDir = dirs.last().toRealPath()

        int threadCount = 8
        int iterations = 50
        ConcurrentLinkedQueue<Throwable> failures = new ConcurrentLinkedQueue<>()
        CountDownLatch startLatch = new CountDownLatch(1)
        def executor = Executors.newFixedThreadPool(threadCount)

        try {
            def futures = (0..<threadCount).collect { int t ->
                executor.submit({
                    try {
                        startLatch.await()
                        for (int i = 0; i < iterations; i++) {
                            Path target = dirs[(t + i) % dirs.size()]
                            switch (i % 3) {
                                case 0 -> ChangeDir.instance.changeDir(target)
                                case 1 -> ChangeDir.instance.changeDir(target.toFile())
                                default -> ChangeDir.instance.changeDir(target.toString())
                            }
                            String cwd = ChangeDir.instance.getCWD()
                            if (cwd == null || cwd.isEmpty()) {
                                throw new AssertionError('getCWD() returned null or empty')
                            }
                        }
                    } catch (Throwable ex) {
                        failures.add(ex)
                    }
                } as Runnable)
            }
            startLatch.countDown()
            futures.each { it.get(30, TimeUnit.SECONDS) }

            assertTrue(failures.isEmpty(), "Concurrent calls threw exceptions: ${failures}")

            ChangeDir.instance.changeDir(finalDir)
            assertAll(
                { assertEquals(finalDir, Path.of(ChangeDir.instance.getCWD()).toRealPath()) },
                { assertEquals(finalDir, Path.of(System.getProperty('user.dir')).toRealPath()) },
                { assertEquals(finalDir, ChangeDir.instance.getCWDFile().toPath().toRealPath()) },
                { assertEquals(finalDir, ChangeDir.instance.getCWDPath().toRealPath()) },
                { assertEquals(finalDir, Path.of(new File('probe.txt').absolutePath).parent.toRealPath()) },
                { assertEquals(finalDir, Path.of('probe.txt').toAbsolutePath().parent.toRealPath()) }
            )
        } finally {
            executor.shutdownNow()
            tempDir.toFile().deleteDir()
        }
    }
}
