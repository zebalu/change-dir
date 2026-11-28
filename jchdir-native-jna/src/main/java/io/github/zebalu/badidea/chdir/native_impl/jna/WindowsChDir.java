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

package io.github.zebalu.badidea.chdir.native_impl.jna;

import com.sun.jna.Native;
import com.sun.jna.WString;
import io.github.zebalu.badidea.chdir.util.LazyInit;

class WindowsChDir implements CommonChDir {
    private static final LazyInit<MsvcrtChDir> msvcrtChDir = new LazyInit<>(()->Native.load("msvcrt", MsvcrtChDir.class));

    @Override
    public boolean chdir(String path) {
        return 0 == msvcrtChDir.get()._wchdir(new WString(path));
    }

    @Override
    public boolean isAvailable() {
        try {
            msvcrtChDir.get();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
