# jchdir

A simple Java library to change the current working directory (`user.dir`, `java.io.File`, `java.nio.file.Path`, and optionally the underlying OS process working directory).

## How to use

Add the dependency in Maven:
```xml
<dependency>
    <groupId>io.github.zebalu</groupId>
    <artifactId>jchdir</artifactId>
    <version>1.1.0</version>
</dependency>
```

or in Gradle:
```groovy
implementation 'io.github.zebalu:jchdir:1.1.0'
```

Then you can call:
```java
import io.github.zebalu.badidea.chdir.ChangeDir;

public class Example {
    public static void main(String[] args) {
        ChangeDir instance = ChangeDir.getInstance();
        instance.changeDir("../other_dir");
    }
}
```

### Required JVM arguments

Any relative `File` / `Path` created **after** calling `changeDir(...)` will resolve against the new working directory. Because this relies on reflection into `java.base`, you must pass:

When used as a JPMS module:
```shell
--add-opens java.base/java.io=change.dir.jchdir.main --add-opens java.base/sun.nio.fs=change.dir.jchdir.main
```

When used on the classpath:
```shell
--add-opens java.base/java.io=ALL-UNNAMED --add-opens java.base/sun.nio.fs=ALL-UNNAMED
```

On **Java 24+** (JEP 500, *Prepare to Make Final Mean Final*), mutating internal `final` fields via reflection may also require passing:
- On the module path: `--enable-final-field-mutation=change.dir.jchdir.main`
- On the classpath: `--enable-final-field-mutation=ALL-UNNAMED`

### Changing the OS-level process directory (native implementations)

By itself, `jchdir` only updates Java's view of the working directory. To also change the underlying OS process working directory (e.g., for child processes or relative native library loading), add **one** of the native implementation modules to your dependencies — `ServiceLoader` will automatically check runtime availability via `NativeChangeDir.isAvailable()` and pick the highest-preference available implementation:

| Artifact | Mechanism | Min Java | Preference | Notes |
| --- | --- | --- | --- | --- |
| `io.github.zebalu:jchdir-native-ffm:1.1.0` | Foreign Function & Memory API | Java 22 | `22` | Recommended on Java 22+ (add `--enable-native-access=change.dir.jchdir.native_impl.ffm` or `ALL-UNNAMED`) |
| `io.github.zebalu:jchdir-native-jna:1.1.0` | JNA | Java 11 | `4` | No bundled native binaries needed |
| `io.github.zebalu:jchdir-native-jni:1.1.0` | JNI | Java 11 | `1` | Bundles native libs for Windows, Linux (glibc/musl), and macOS (`x86_64` & `aarch64`) |

- **Automatic fallback & inspection:** If a higher-preference provider cannot be used in the current JVM (for example, `jchdir-native-ffm` without `--enable-native-access` or running on an older JDK), `ServiceLoader` skips it and automatically falls back to the next available provider (e.g., JNA or JNI). Call `ChangeDir.getInstance().hasNativeSupport()` to check whether an OS-level provider is active.
- **Atomic failure handling:** When a native provider is active and OS-level `chdir` fails, `changeDir(...)` throws an `IllegalStateException` and leaves Java's working directory (`user.dir`, `File`, `Path`) untouched.

Windows Unicode paths are supported across all three native implementations via `_wchdir`.

## Building from source

- **Java modules** (requires JDK 21 to run Gradle; JDK 11 & 22 toolchains are auto-provisioned via Foojay):
  ```shell
  ./gradlew build
  ```
- **JNI native library** (separate Gradle project in `cpp/`):
  ```shell
  cd cpp
  ./gradlew assemble              # builds for current OS/arch
  ./gradlew copyToJniResources    # copies into jchdir-native-jni/src/main/resources/natives/<target>/
  ```

## Should you use this project?

**NO!** Changing the working directory of a running JVM is global mutable state and can break assumptions in the JDK and third-party libraries.

Then why does this project exist? I was challenged to solve this problem, so I did. That does not mean you should use it in production...
