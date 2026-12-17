package org.example.model;

import java.util.List;

public record JarReport(
        String jarFile,
        String analyzerApi,
        ProjectMetrics project,
        List<ClassMetrics> classes
) {

    public static JarReport of(String jarFile, String analyzerApi, List<ClassMetrics> classes) {
        List<ClassMetrics> classesCopy = classes != null ? List.copyOf(classes) : List.of();
        ProjectMetrics projectMetrics = ProjectMetrics.of(classes);
        return new JarReport(jarFile, analyzerApi, projectMetrics, classesCopy);
    }
}
