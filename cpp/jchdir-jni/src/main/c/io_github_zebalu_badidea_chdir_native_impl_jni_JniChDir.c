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

#include "io_github_zebalu_badidea_chdir_native_impl_jni_JniChDir.h"

#ifdef _WIN32
    #include <direct.h>
    #include <stdlib.h>
    #include <string.h>
    #include <wchar.h>
#else
    #include <unistd.h>
#endif

JNIEXPORT jint JNICALL Java_io_github_zebalu_badidea_chdir_native_1impl_jni_JniChDir_chDir(JNIEnv *env, jobject jobj, jstring jstr) {
    int result;
    #ifdef _WIN32
        jsize len = (*env)->GetStringLength(env, jstr);
        const jchar *chars = (*env)->GetStringChars(env, jstr, NULL);
        if (chars == NULL) {
            return -1;
        }
        wchar_t *wpath = (wchar_t *)malloc(((size_t)len + 1) * sizeof(wchar_t));
        if (wpath == NULL) {
            (*env)->ReleaseStringChars(env, jstr, chars);
            return -1;
        }
        memcpy(wpath, chars, (size_t)len * sizeof(wchar_t));
        wpath[len] = L'\0';
        result = _wchdir(wpath);
        free(wpath);
        (*env)->ReleaseStringChars(env, jstr, chars);
    #else
        const char *nativeString = (*env)->GetStringUTFChars(env, jstr, NULL);
        if (nativeString == NULL) {
            return -1;
        }
        result = chdir(nativeString);
        (*env)->ReleaseStringUTFChars(env, jstr, nativeString);
    #endif
    return result;
}
