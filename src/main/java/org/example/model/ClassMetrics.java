package org.example.model;

import java.util.List;

public record ClassMetrics(
        String className,
        String superClassName,
        List<String> interfaces,
        int inheritanceDepth,      // 0, если родителя нет в JAR
        int declaredFieldsCount,
        int overriddenMethodsCount,
        AbcMetrics abc
) {
}
