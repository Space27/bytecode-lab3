package org.example.parser;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Тесты JarParser")
class JarParserTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Должен парсить обычные классы и исключать module-info, package-info и META-INF/versions")
    void parseJar_shouldFilterSpecialAndMultiReleaseEntries() throws IOException {
        Path jarPath = tempDir.resolve("sample.jar");
        List<String> parsedMarkers = new ArrayList<>();

        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jarPath))) {
            writeEntry(jos, "com/example/", null);
            writeEntry(jos, "com/example/Alpha.class", "alpha".getBytes(StandardCharsets.UTF_8));
            writeEntry(jos, "com/example/package-info.class", "pkg".getBytes(StandardCharsets.UTF_8));
            writeEntry(jos, "module-info.class", "mod".getBytes(StandardCharsets.UTF_8));
            writeEntry(jos, "com/example/module-info.class", "submod".getBytes(StandardCharsets.UTF_8));
            writeEntry(jos, "META-INF/versions/21/com/example/Alpha.class", "mr".getBytes(StandardCharsets.UTF_8));
            writeEntry(jos, "com/example/readme.txt", "txt".getBytes(StandardCharsets.UTF_8));
        }

        BytecodeParser stubParser = bytes -> {
            String name = new String(bytes, StandardCharsets.UTF_8);
            parsedMarkers.add(name);
            return new RawClass(name, "java/lang/Object", List.of(), 0x0001, 0, List.of());
        };

        JarParser jarParser = new JarParser();

        List<RawClass> byPath = jarParser.parseJar(jarPath, stubParser);
        assertThat(byPath).extracting(RawClass::name).containsExactly("alpha");
        assertThat(parsedMarkers).containsExactly("alpha");

        parsedMarkers.clear();
        try (JarFile jarFile = new JarFile(jarPath.toFile())) {
            List<RawClass> byJarFile = jarParser.parseJar(jarFile, stubParser);
            assertThat(byJarFile).extracting(RawClass::name).containsExactly("alpha");
            assertThat(parsedMarkers).containsExactly("alpha");
        }
    }

    private static void writeEntry(JarOutputStream jos, String name, byte[] content) throws IOException {
        jos.putNextEntry(new JarEntry(name));
        if (content != null) {
            jos.write(content);
        }
        jos.closeEntry();
    }
}
