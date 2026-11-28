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
import io.github.zebalu.badidea.chdir.util.OsUtil;

import java.io.File;
import java.io.IOException;
import java.lang.System.Logger.Level;
import java.lang.reflect.Field;
import java.lang.reflect.InaccessibleObjectException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Utility class to Change directory. It is designed to only be used through its static instance, that you can obtain by
 * <code>getInstance()</code> method.
 */
public final class ChangeDir {

    private static final System.Logger LOG = System.getLogger(ChangeDir.class.getName());
    private static final LazyInit<ChangeDir> LAZY_INSTANCE = new LazyInit<>(()->new ChangeDir(ChdirConfig.getInstance()));

    /**
     * Returns to you the only instance to be used.
     * @return the thread-safe {@link ChangeDir} instance
     */
    public static ChangeDir getInstance() {
        return LAZY_INSTANCE.get();
    }

    private final Lock lock;
    private final Level logLevel;
    private final NativeChangeDir nativeChangeDir;

    private String dir;
    private final Object fileObject;
    private final Field fileField;

    private final boolean asByteArray;
    private final Object pathObject;
    private final Field pathField;
    private final Field windowsDefaultRootField;
    private final Field windowsDriveDirCacheField;

    private ChangeDir(ChdirConfig config) {
        lock = new ReentrantLock(config.fairLock());
        logLevel = config.logLevel();
        nativeChangeDir = NativeChangeDirLoader.getInstance();
        LOG.log(logLevel, "Using native implementation: {0}", nativeChangeDir.getClass().getName());
        dir = System.getProperty("user.dir");
        try {
            Field fileFs = findFileSystemField();
            fileFs.setAccessible(true);
            fileObject = fileFs.get(null);
            fileField = fileObject.getClass().getDeclaredField("userDir");
            fileField.setAccessible(true);

            Path currentUserDir = Paths.get(dir);
            Field pathFs = currentUserDir.getClass().getDeclaredField("fs");
            pathFs.setAccessible(true);

            if (OsUtil.isWindows()) {
                pathObject = pathFs.get(currentUserDir);
                pathField = pathObject.getClass().getDeclaredField("defaultDirectory");
                pathField.setAccessible(true);
                windowsDefaultRootField = pathObject.getClass().getDeclaredField("defaultRoot");
                windowsDefaultRootField.setAccessible(true);
                Field driveDirCacheField = null;
                try {
                    driveDirCacheField = fileObject.getClass().getDeclaredField("DRIVE_DIR_CACHE");
                    driveDirCacheField.setAccessible(true);
                } catch (NoSuchFieldException ignored) {
                }
                windowsDriveDirCacheField = driveDirCacheField;
                asByteArray = false;
            } else {
                pathObject = pathFs.get(currentUserDir);
                Field[] declaredFields = pathObject.getClass().getDeclaredFields();
                Field found = null;
                for (int i = 0; i < declaredFields.length && found == null; ++i) {
                    Field field = declaredFields[i];
                    if (field.getName().equals("userDir")) {
                        found = field;
                        found.setAccessible(true);
                    }
                }
                if (found == null) {
                    found = findDefaultDirectoryField(pathObject.getClass().getSuperclass(), 2);
                    asByteArray = true;
                    enableUnixResolveAgainstDefaultDirectory(found.getDeclaringClass(), pathObject);
                } else {
                    asByteArray = false;
                }
                pathField = found;
                windowsDefaultRootField = null;
                windowsDriveDirCacheField = null;
            }
        } catch (NoSuchFieldException | IllegalArgumentException | IllegalAccessException |
                 InaccessibleObjectException e) {
            LOG.log(Level.ERROR, "probably missing jvm params: --add-opens java.base/java.io=change.dir.jchdir.main --add-opens java.base/sun.nio.fs=change.dir.jchdir.main");
            LOG.log(Level.ERROR, "or: --add-opens java.base/java.io=ALL-UNNAMED --add-opens java.base/sun.nio.fs=ALL-UNNAMED");
            LOG.log(Level.ERROR, "Can not get required fields to set", e);
            throw new IllegalStateException("Can not initialise", e);
        }
    }

    /**
     * Checks whether a native OS-level directory change implementation is active.
     *
     * @return {@code true} if a native provider is active, {@code false} if only Java-level state is updated
     */
    public boolean hasNativeSupport() {
        return nativeChangeDir.preference() > 0;
    }

    /**
     * Changes the current working directory to the one given directory. At first it turns the directory into an absolute path, if possible.
     * This method is thread-safe.
     * @param dir the new working directory
     * @throws NullPointerException in case {@code dir} is {@code null}
     * @throws IllegalArgumentException in case the specified directory is not available, does not exists, or not a directory
     * @throws IllegalStateException in case a native provider is active and changing the OS working directory fails
     * @throws RuntimeException if can not change specified fields of underlying FileSystem abstraction
     */
    public void changeDir(String dir) {
        Objects.requireNonNull(dir, "dir must not be null");
        lock.lock();
        try {
            String toSet = ensureAbsolutePathToValidFolder(dir);
            if (hasNativeSupport()) {
                boolean nativeSuccess = nativeChangeDir.changeDir(toSet);
                if (!nativeSuccess) {
                    LOG.log(Level.WARNING, "Can not change native directory to: {0}", toSet);
                    throw new IllegalStateException("Native chdir failed for directory: " + toSet);
                }
            }
            String previousDir = this.dir;
            try {
                applyJavaDirectory(toSet);
            } catch (IllegalAccessException e) {
                rollbackDirectory(previousDir, e);
                throw new RuntimeException(e);
            } catch (RuntimeException | Error e) {
                rollbackDirectory(previousDir, e);
                throw e;
            }
        } finally {
            lock.unlock();
        }
    }

    private void applyJavaDirectory(String target) throws IllegalAccessException {
        this.dir = target;
        System.setProperty("user.dir", target);
        fileField.set(fileObject, target);
        if (!asByteArray) {
            pathField.set(pathObject, target);
        } else {
            pathField.set(pathObject, target.getBytes(StandardCharsets.UTF_8));
        }
        if (windowsDefaultRootField != null) {
            Path root = Path.of(target).getRoot();
            if (root != null) {
                windowsDefaultRootField.set(pathObject, root.toString());
            }
        }
        if (windowsDriveDirCacheField != null) {
            Object cache = windowsDriveDirCacheField.get(null);
            if (cache instanceof Object[]) {
                Arrays.fill((Object[]) cache, null);
            }
        }
    }

    private void rollbackDirectory(String previousDir, Throwable cause) {
        if (hasNativeSupport()) {
            try {
                nativeChangeDir.changeDir(previousDir);
            } catch (Throwable suppressed) {
                cause.addSuppressed(suppressed);
            }
        }
        try {
            applyJavaDirectory(previousDir);
        } catch (Throwable suppressed) {
            cause.addSuppressed(suppressed);
        }
    }

    private static String ensureAbsolutePathToValidFolder(String dir) {
        try {
            File absCanonFile = new File(dir).getCanonicalFile().getAbsoluteFile();
            if (!absCanonFile.exists()) {
                throw new IllegalArgumentException("You can not set current working directory to a non existing folder");
            }
            if (!absCanonFile.isDirectory()) {
                throw new IllegalArgumentException("You can not set current working directory to a regular file");
            }
            return absCanonFile.getPath();
        } catch (IOException ioe) {
            throw new IllegalArgumentException("Can not use path: " + dir, ioe);
        }
    }

    private static Field findFileSystemField() throws NoSuchFieldException {
        try {
            return File.class.getDeclaredField("FS");
        } catch (NoSuchFieldException e) {
            return File.class.getDeclaredField("fs");
        }
    }

    private static void enableUnixResolveAgainstDefaultDirectory(Class<?> unixFsClass, Object pathObject) {
        try {
            Field needResolveField = unixFsClass.getDeclaredField("needToResolveAgainstDefaultDirectory");
            needResolveField.setAccessible(true);
            needResolveField.setBoolean(pathObject, true);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            LOG.log(Level.DEBUG, "Could not set needToResolveAgainstDefaultDirectory on " + unixFsClass.getName(), e);
        }
    }

    private static Field findDefaultDirectoryField(Class<?> clazz, int depthRemaining) {
        if (clazz == null || depthRemaining <= 0) {
            throw new IllegalStateException("Not supported OS / File System.");
        }
        for (Field field : clazz.getDeclaredFields()) {
            if (field.getName().equals("defaultDirectory")) {
                field.setAccessible(true);
                return field;
            }
        }
        return findDefaultDirectoryField(clazz.getSuperclass(), depthRemaining - 1);
    }

    /**
     * Changes the current working directory to the one given directory. At first it turns the directory into an absolute path, if possible.
     * This method is thread-safe.
     *
     * @param file the new working directory
     * @throws NullPointerException in case {@code file} is {@code null}
     * @throws IllegalArgumentException in case the specified directory is not available, does not exists, or not a directory
     * @throws IllegalStateException in case a native provider is active and changing the OS working directory fails
     * @throws RuntimeException if can not change specified fields of underlying FileSystem abstraction
     */
    public void changeDir(File file) {
        Objects.requireNonNull(file, "file must not be null");
        changeDir(file.getPath());
    }

    /**
     * Changes the current working directory to the one given directory. At first it turns the directory into an absolute path, if possible.
     * This method is thread-safe.
     *
     * @param path the new working directory
     * @throws NullPointerException in case {@code path} is {@code null}
     * @throws IllegalArgumentException in case {@code path} does not belong to the default {@code FileSystem}, or the specified directory is not available, does not exists, or not a directory
     * @throws IllegalStateException in case a native provider is active and changing the OS working directory fails
     * @throws RuntimeException if can not change specified fields of underlying FileSystem abstraction
     */
    public void changeDir(Path path) {
        Objects.requireNonNull(path, "path must not be null");
        if (!FileSystems.getDefault().equals(path.getFileSystem())) {
            throw new IllegalArgumentException("Path must belong to the default FileSystem");
        }
        changeDir(path.toString());
    }

    /**
     * Returns the current working directory as String
     * This method is thread-safe.
     *
     * @return absolute path of current working directory
     */
    public String getCWD() {
        lock.lock();
        try {
            return dir;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Returns the current working directory as an absolute path
     * This method is thread-safe.
     *
     * @return the absolute file of current working directory.
     */
    public File getCWDFile() {
        return new File(getCWD());
    }

    /**
     * Returns the current working directory as an absolute path.
     * This method is thread-safe.
     *
     * @return the absolute path of the current working directory.
     */
    public Path getCWDPath() {
        return Path.of(getCWD());
    }
}
