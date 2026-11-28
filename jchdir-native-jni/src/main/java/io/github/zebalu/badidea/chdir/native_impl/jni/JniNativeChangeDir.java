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

package io.github.zebalu.badidea.chdir.native_impl.jni;

import io.github.zebalu.badidea.chdir.NativeChangeDir;
import io.github.zebalu.badidea.chdir.util.LazyInit;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * JNI based implementation of the {@link NativeChangeDir} interface. During first usage it extracts the
 * platform-appropriate native library (.dll, .so, or .dylib) into {@code java.io.tmpdir} using a
 * content-hashed filename to avoid version collisions.
 * Should not be used directly, only through the {@link io.github.zebalu.badidea.chdir.ChangeDir} instance.
 */
public class JniNativeChangeDir implements NativeChangeDir {
    private static final System.Logger LOG = System.getLogger(JniNativeChangeDir.class.getName());
    private static final LazyInit<JniChDir> INSTANCE = new LazyInit<>(() -> {
        loadLibrary();
        return new JniChDir();
    });

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean changeDir(String dir) {
        return 0 == INSTANCE.get().chDir(dir);
    }

    /**
     * Returns 1 as preference number
     * @return always 1
     */
    @Override
    public int preference() {
        return 1;
    }

    private static void loadLibrary() {
        String toLoad = getOrCreateLibPath();
        System.load(toLoad);
    }

    private static String getOrCreateLibPath() {
        String os = detectOs();
        String arch = detectArch();
        String platform = "linux".equals(os)
                ? os + "-" + arch + "-" + detectLinuxLibc()
                : os + "-" + arch;
        String baseName = "windows".equals(os) ? "jchdir_jni" : "libjchdir_jni";
        String ext = libraryExtension(os);
        String fileName = baseName + "." + ext;

        String resourcePath = "/natives/" + platform + "/" + fileName;
        byte[] libBytes = readResourceBytes(resourcePath);
        if (libBytes == null) {
            // Fallback to legacy root resource location
            String legacyPath = "/" + fileName;
            libBytes = readResourceBytes(legacyPath);
            if (libBytes == null) {
                throw new IllegalStateException("Native library missing from classpath: tried " + resourcePath + " and " + legacyPath);
            }
            LOG.log(System.Logger.Level.DEBUG, "Falling back to legacy native resource: {0}", legacyPath);
        }

        String hash = shortSha256(libBytes);
        Path tmpDir = Path.of(System.getProperty("java.io.tmpdir"));
        Path libPath = tmpDir.resolve(baseName + "-" + platform + "-" + hash + "." + ext);
        if (!Files.exists(libPath)) {
            writeAtomically(libBytes, tmpDir, libPath, baseName, ext);
        }
        LOG.log(System.Logger.Level.DEBUG, "Loading native library: {0}", libPath);
        return libPath.toString();
    }

    private static byte[] readResourceBytes(String resourcePath) {
        try (InputStream is = JniNativeChangeDir.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                return null;
            }
            return is.readAllBytes();
        } catch (IOException ioe) {
            throw new IllegalStateException("Cannot read native library resource: " + resourcePath, ioe);
        }
    }

    private static void writeAtomically(byte[] bytes, Path tmpDir, Path target, String prefix, String ext) {
        Path tempFile = null;
        try {
            tempFile = Files.createTempFile(tmpDir, prefix + "-", "." + ext);
            Files.write(tempFile, bytes);
            try {
                Files.move(tempFile, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ioe) {
            if (Files.exists(target)) {
                // Another process may have extracted the identical file concurrently
                return;
            }
            throw new IllegalStateException("Cannot extract native library to " + target, ioe);
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static String detectOs() {
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (osName.contains("win")) {
            return "windows";
        }
        if (osName.contains("mac") || osName.contains("darwin")) {
            return "macos";
        }
        if (osName.contains("linux")) {
            return "linux";
        }
        throw new IllegalStateException("Unsupported operating system: " + osName);
    }

    private static String detectArch() {
        String osArch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        if ("amd64".equals(osArch) || "x86_64".equals(osArch)) {
            return "x86_64";
        }
        if ("aarch64".equals(osArch) || "arm64".equals(osArch)) {
            return "aarch64";
        }
        throw new IllegalStateException("Unsupported CPU architecture: " + osArch);
    }

    private static String detectLinuxLibc() {
        Path libDir = Path.of("/lib");
        if (Files.isDirectory(libDir)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(libDir, "ld-musl-*.so*")) {
                if (stream.iterator().hasNext()) {
                    return "musl";
                }
            } catch (IOException ignored) {
            }
        }
        try {
            Path maps = Path.of("/proc/self/maps");
            if (Files.isReadable(maps) && Files.readString(maps).contains("musl")) {
                return "musl";
            }
        } catch (IOException ignored) {
        }
        return "glibc";
    }

    private static String libraryExtension(String os) {
        switch (os) {
            case "windows":
                return "dll";
            case "macos":
                return "dylib";
            default:
                return "so";
        }
    }

    private static String shortSha256(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder(16);
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02x", digest[i]));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
