package org.genealogyarchive.candidate;

import org.genealogyarchive.data.ownership.MaintenanceRefused;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Finding 100-03: which package runs is found from the running code. */
class RunningExecutableTest {

    @TempDir
    Path temp;

    /** The same class, loaded from the package as a process that runs it would. */
    static RunningExecutable runningFrom(Path jar) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null)) {
            return RunningExecutable.of(loader.loadClass(RunningExecutable.class.getName()));
        }
    }

    private Path jar() throws Exception {
        Path jar = Files.createDirectories(temp.resolve("with a space")).resolve("tool.jar");
        String name = RunningExecutable.class.getName().replace('.', '/') + ".class";
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar)); var in = RunningExecutable.class.getClassLoader().getResourceAsStream(name)) {
            out.putNextEntry(new JarEntry(name));
            in.transferTo(out);
            out.closeEntry();
        }
        return jar;
    }

    @Test
    void thePackageIsFoundAndHasToStayTheSame() throws Exception {
        Path jar = jar();
        RunningExecutable running = runningFrom(jar);
        assertThat(running.file()).isEqualTo(jar.toRealPath());
        assertThat(running.sha256()).isEqualTo(ProtectedFiles.sha256(jar));
        Files.writeString(jar, "x", StandardOpenOption.APPEND);
        assertThatThrownBy(running::sha256).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("replaced while it runs");
        Files.delete(jar);
        assertThatThrownBy(running::sha256).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("cannot be read");
    }

    @Test
    void whatIsNotOnePackageIsNotIdentified() {
        assertThatThrownBy(() -> RunningExecutable.of(Object.class)).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("not identified");
        // These tests run from a directory of classes.
        assertThatThrownBy(RunningExecutable::capture).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("not one package file");
    }

    @Test
    void aSpringBootPackageIsTheFileAroundItsClasses() {
        String root = temp.toUri().toString().replaceFirst("^file:/+", "/");
        assertThat(RunningExecutable.containing("jar:nested:" + root + "a%20b.jar/!BOOT-INF/classes/!/")).isEqualTo(temp.resolve("a b.jar"));
        assertThat(RunningExecutable.containing("jar:file:" + root + "a.jar!/BOOT-INF/classes!/")).isEqualTo(temp.resolve("a.jar"));
        assertThatThrownBy(() -> RunningExecutable.containing("jar:nested:" + root + "a.jar")).isInstanceOf(IllegalArgumentException.class);
    }
}
