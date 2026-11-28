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
    #include <stdint.h>
    #include <stdlib.h>
    #include <unistd.h>

static char *utf16_to_utf8(const jchar *chars, jsize len) {
    if (len < 0) {
        return NULL;
    }
    char *out = (char *)malloc((size_t)len * 3 + 1);
    if (out == NULL) {
        return NULL;
    }
    size_t pos = 0;
    for (jsize i = 0; i < len; ++i) {
        uint16_t ch = (uint16_t)chars[i];
        if (ch == 0) {
            free(out);
            return NULL;
        }
        if (ch < 0x80u) {
            out[pos++] = (char)ch;
        } else if (ch < 0x800u) {
            out[pos++] = (char)(0xC0u | (ch >> 6));
            out[pos++] = (char)(0x80u | (ch & 0x3Fu));
        } else if (ch >= 0xD800u && ch <= 0xDBFFu) {
            if (i + 1 >= len) {
                free(out);
                return NULL;
            }
            uint16_t low = (uint16_t)chars[++i];
            if (low < 0xDC00u || low > 0xDFFFu) {
                free(out);
                return NULL;
            }
            uint32_t cp = 0x10000u + (((uint32_t)(ch - 0xD800u) << 10) | (uint32_t)(low - 0xDC00u));
            out[pos++] = (char)(0xF0u | (cp >> 18));
            out[pos++] = (char)(0x80u | ((cp >> 12) & 0x3Fu));
            out[pos++] = (char)(0x80u | ((cp >> 6) & 0x3Fu));
            out[pos++] = (char)(0x80u | (cp & 0x3Fu));
        } else if (ch >= 0xDC00u && ch <= 0xDFFFu) {
            free(out);
            return NULL;
        } else {
            out[pos++] = (char)(0xE0u | (ch >> 12));
            out[pos++] = (char)(0x80u | ((ch >> 6) & 0x3Fu));
            out[pos++] = (char)(0x80u | (ch & 0x3Fu));
        }
    }
    out[pos] = '\0';
    return out;
}
#endif

JNIEXPORT jint JNICALL Java_io_github_zebalu_badidea_chdir_native_1impl_jni_JniChDir_chDir(JNIEnv *env, jobject jobj, jstring jstr) {
    if (jstr == NULL) {
        return -1;
    }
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
        jsize len = (*env)->GetStringLength(env, jstr);
        const jchar *chars = (*env)->GetStringChars(env, jstr, NULL);
        if (chars == NULL) {
            return -1;
        }
        char *utf8Path = utf16_to_utf8(chars, len);
        (*env)->ReleaseStringChars(env, jstr, chars);
        if (utf8Path == NULL) {
            return -1;
        }
        result = chdir(utf8Path);
        free(utf8Path);
    #endif
    return result;
}
