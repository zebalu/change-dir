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

package io.github.zebalu.badidea.chdir.native_impl.ffm;

import io.github.zebalu.badidea.chdir.NativeChangeDir;
import io.github.zebalu.badidea.chdir.util.LazyInit;
import io.github.zebalu.badidea.chdir.util.OsUtil;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Accessing platform dependent change directory functionality based on operating system.
 * On Windows it uses <code>msvcrt</code>'s <code>_wchdir</code> on other systems it uses
 * <code>libc</code>'s <code>chdir</code> method.
 */
public class FfmChangeDir implements NativeChangeDir {

    private static final LazyInit<MethodHandle> METHOD_HANDLE = new LazyInit<>(() -> {
        Linker linker = Linker.nativeLinker();
        boolean isWindows = OsUtil.isWindows();
        String name = isWindows ? "_wchdir" : "chdir";
        MemorySegment methodAddress = linker.defaultLookup().find(name)
                .or(() -> isWindows
                        ? SymbolLookup.libraryLookup("msvcrt", Arena.global()).find(name)
                        : Optional.empty())
                .orElseThrow(() -> new IllegalStateException("Cannot find native function: " + name));
        return linker.downcallHandle(methodAddress, FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    });

    /**
     * Creates an instance of {@link FfmChangeDir} without any explicit initialisation. If any previous instances
     * have initialised the shared global state, the same state will be used by this instance as well.
     * Global state is only initialised up on first use.
     */
    public FfmChangeDir() {
    }

    /**
     * Call's native change dir logic through FFM API.
     * @param dir the absolute path of a directory.
     * @return <code>true</code> if change was successful.
     * @throws IllegalStateException in case underlying native access throws exception.
     */
    @Override
    public boolean changeDir(String dir) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment cString = OsUtil.isWindows()
                    ? arena.allocateFrom(dir, StandardCharsets.UTF_16LE)
                    : arena.allocateFrom(dir);
            int result = (int) METHOD_HANDLE.get().invokeExact(cString);
            return 0 == result;
        } catch (Throwable t) {
            throw new IllegalStateException("Could not call native function", t);
        }
    }

    /**
     * Returns 22 as preference number
     *
     * @return 22 always
     */
    @Override
    public int preference() {
        return 22;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isAvailable() {
        try {
            METHOD_HANDLE.get();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
