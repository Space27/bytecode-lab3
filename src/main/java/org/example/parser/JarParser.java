package org.example.parser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class JarParser {

    public List<RawClass> parseJar(Path jarPath, BytecodeParser parser) throws IOException {
        try (JarFile jarFile = new JarFile(jarPath.toFile())) {
            return parseJar(jarFile, parser);
        }
    }

    public List<RawClass> parseJar(JarFile jarFile, BytecodeParser parser) throws IOException {
        List<RawClass> classes = new ArrayList<>();
        Enumeration<JarEntry> entries = jarFile.entries();

        while (entries.hasMoreElements()) {
            JarEntry entry = entries.nextElement();
            if (entry.isDirectory() || isExcludedClass(entry.getRealName())) {
                continue;
            }
            try (InputStream in = jarFile.getInputStream(entry)) {
                classes.add(parser.parseClass(in.readAllBytes()));
            }
        }

        return classes;
    }

    private static boolean isExcludedClass(String entryName) {
        if (!entryName.endsWith(".class")) {
            return true;
        } else if (entryName.startsWith("META-INF/versions/")) {
            return true;
        }
        String fileName = entryName.substring(entryName.lastIndexOf('/') + 1);
        return "module-info.class".equals(fileName) || "package-info.class".equals(fileName);
    }
}
