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
import java.nio.file.DirectoryStream;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Locale;

/**
 * JNI based implementation of the {@link NativeChangeDir} interface. During first usage it extracts the
 * platform-appropriate native library (.dll, .so, or .dylib) into a private temporary directory
 * created specifically for this JVM process.
 * Should not be used directly, only through the {@link io.github.zebalu.badidea.chdir.ChangeDir} instance.
 */
public class JniNativeChangeDir implements NativeChangeDir {
    private static final System.Logger LOG = System.getLogger(JniNativeChangeDir.class.getName());
    private static volatile Path extractedLibPath;
    private static final LazyInit<JniChDir> INSTANCE = new LazyInit<>(() -> {
        loadLibrary();
        return new JniChDir();
    });

    /**
     * Creates a new {@link JniNativeChangeDir} instance.
     */
    public JniNativeChangeDir() {
    }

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

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isAvailable() {
        try {
            INSTANCE.get();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static Path getExtractedLibPath() {
        return extractedLibPath;
    }

    private static void loadLibrary() {
        Path toLoad = extractLibrary();
        extractedLibPath = toLoad;
        System.load(toLoad.toString());
    }

    private static Path extractLibrary() {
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

        boolean posix = FileSystems.getDefault().supportedFileAttributeViews().contains("posix");
        try {
            Path tempDir = posix
                    ? Files.createTempDirectory("jchdir-jni-",
                            PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")))
                    : Files.createTempDirectory("jchdir-jni-");
            Path libFile = tempDir.resolve(fileName);
            Files.write(libFile, libBytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            if (posix) {
                Files.setPosixFilePermissions(libFile, PosixFilePermissions.fromString("rwx------"));
            }
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    Files.deleteIfExists(libFile);
                } catch (IOException ignored) {
                }
                try {
                    Files.deleteIfExists(tempDir);
                } catch (IOException ignored) {
                }
            }, "jchdir-jni-cleanup"));
            LOG.log(System.Logger.Level.DEBUG, "Loading native library: {0}", libFile);
            return libFile;
        } catch (IOException ioe) {
            throw new IllegalStateException("Cannot extract native library " + fileName, ioe);
        }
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
}
