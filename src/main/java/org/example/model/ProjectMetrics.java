package org.example.model;

import java.util.List;

public record ProjectMetrics(
        int analyzedClassesCount,
        int maxInheritanceDepth,
        double avgInheritanceDepth,
        double avgOverriddenMethods,
        double avgDeclaredFields,
        AbcMetrics projectAbc
) {

    public static ProjectMetrics of(List<ClassMetrics> classes) {
        if (classes == null || classes.isEmpty()) {
            return new ProjectMetrics(0, 0, 0.0, 0.0, 0.0, AbcMetrics.of(0, 0, 0));
        }

        int count = classes.size();
        int maxDepth = classes.stream()
                .mapToInt(ClassMetrics::inheritanceDepth)
                .max()
                .orElse(0);
        double avgDepth = classes.stream()
                .mapToInt(ClassMetrics::inheritanceDepth)
                .average()
                .orElse(0.0);
        double avgOverridden = classes.stream()
                .mapToInt(ClassMetrics::overriddenMethodsCount)
                .average()
                .orElse(0.0);
        double avgFields = classes.stream()
                .mapToInt(ClassMetrics::declaredFieldsCount)
                .average()
                .orElse(0.0);

        int totalA = classes.stream().mapToInt(c -> c.abc().assignments()).sum();
        int totalB = classes.stream().mapToInt(c -> c.abc().branches()).sum();
        int totalC = classes.stream().mapToInt(c -> c.abc().conditions()).sum();

        return new ProjectMetrics(
                count,
                maxDepth,
                avgDepth,
                avgOverridden,
                avgFields,
                AbcMetrics.of(totalA, totalB, totalC)
        );
    }
}