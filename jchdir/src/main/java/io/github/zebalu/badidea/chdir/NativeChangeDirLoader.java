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

package io.github.zebalu.badidea.chdir;

import io.github.zebalu.badidea.chdir.util.LazyInit;

import java.lang.System.Logger.Level;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.ServiceLoader;

class NativeChangeDirLoader {

    private static final System.Logger LOG = System.getLogger(NativeChangeDirLoader.class.getName());
    private static final LazyInit<ServiceLoader<NativeChangeDir>> LOADER = new LazyInit<>(() -> ServiceLoader.load(NativeChangeDir.class));
    private static final LazyInit<NativeChangeDir> INSTANCE = new LazyInit<>(NativeChangeDirLoader::loadGreatestPreference);
    private static final Comparator<NativeChangeDir> PREFERENCE_COMPARATOR = Comparator.comparingInt(NativeChangeDir::preference);

    static NativeChangeDir getInstance() {
        return INSTANCE.get();
    }

    private static NativeChangeDir loadGreatestPreference() {
        List<NativeChangeDir> candidates = new ArrayList<>();
        try {
            for (ServiceLoader.Provider<NativeChangeDir> provider : (Iterable<ServiceLoader.Provider<NativeChangeDir>>) LOADER.get().stream()::iterator) {
                try {
                    candidates.add(provider.get());
                } catch (Throwable t) {
                    LOG.log(Level.DEBUG, "Skipping native chdir provider due to instantiation failure", t);
                }
            }
        } catch (Throwable t) {
            LOG.log(Level.DEBUG, "Error iterating native chdir providers", t);
        }
        candidates.sort(PREFERENCE_COMPARATOR.reversed());
        for (NativeChangeDir candidate : candidates) {
            try {
                if (candidate.isAvailable()) {
                    return candidate;
                }
                LOG.log(Level.DEBUG, "Native chdir provider is not available: {0}", candidate.getClass().getName());
            } catch (Throwable t) {
                LOG.log(Level.DEBUG, "Skipping native chdir provider due to availability check failure: " + candidate.getClass().getName(), t);
            }
        }
        return new NoNativeChangeDir();
    }

    private static class NoNativeChangeDir implements NativeChangeDir {

        @Override
        public boolean changeDir(String dir) {
            return false;
        }

        @Override
        public int preference() {
            return 0;
        }

        @Override
        public boolean isAvailable() {
            return false;
        }
    }
}
