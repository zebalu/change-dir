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

package io.github.zebalu.badidea.chdir.util

import org.junit.jupiter.api.Test

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertSame
import static org.junit.jupiter.api.Assertions.assertThrows
import static org.junit.jupiter.api.Assertions.assertTrue

class LazyInitTest {

    @Test
    void 'rejects null supplier'() {
        assertThrows(IllegalArgumentException, { new LazyInit<String>(null) })
    }

    @Test
    void 'throws IllegalStateException when supplier returns null'() {
        LazyInit<String> lazy = new LazyInit<String>({ null })
        assertThrows(IllegalStateException, { lazy.get() })
    }

    @Test
    void 'initializes exactly once across concurrent threads'() {
        int threadCount = 8
        AtomicInteger calls = new AtomicInteger(0)
        Object expected = new Object()
        LazyInit<Object> lazy = new LazyInit<Object>({
            calls.incrementAndGet()
            expected
        })

        CountDownLatch startLatch = new CountDownLatch(1)
        def results = Collections.synchronizedList([])
        def executor = Executors.newFixedThreadPool(threadCount)
        try {
            def futures = (0..<threadCount).collect {
                executor.submit({
                    startLatch.await()
                    results.add(lazy.get())
                } as Runnable)
            }
            startLatch.countDown()
            futures.each { it.get(10, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        assertEquals(1, calls.get())
        assertEquals(threadCount, results.size())
        results.each { assertSame(expected, it) }
        assertTrue(results.every { it.is(expected) })
    }
}
