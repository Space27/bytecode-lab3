package org.example.model;

import org.example.parser.RawClass;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassFile;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@DisplayName("Тесты MetricsCalculator")
class MetricsCalculatorTest {

    @Test
    @DisplayName("Должен считать глубину наследования, переопределения, поля и ABC")
    void calculateClasses_shouldComputeMetricsAccurately() {
        RawClass base = new RawClass(
                "com/example/Base",
                "java/lang/Object",
                List.of(),
                ClassFile.ACC_PUBLIC,
                1,
                List.of(
                        new RawClass.RawMethod("<init>", "()V", ClassFile.ACC_PUBLIC, true, 1, 1, 0),
                        new RawClass.RawMethod("pubMethod", "()V", ClassFile.ACC_PUBLIC, true, 1, 0, 0),
                        new RawClass.RawMethod("pkgMethod", "()V", 0, true, 0, 0, 0),
                        new RawClass.RawMethod("privMethod", "()V", ClassFile.ACC_PRIVATE, true, 0, 0, 0),
                        new RawClass.RawMethod("statMethod", "()V", ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, true, 0, 0, 0)
                )
        );

        RawClass childSamePkg = new RawClass(
                "com/example/Child",
                "com/example/Base",
                List.of("com/example/Marker"),
                ClassFile.ACC_PUBLIC,
                2,
                List.of(
                        new RawClass.RawMethod("<init>", "()V", ClassFile.ACC_PUBLIC, true, 0, 1, 0),
                        new RawClass.RawMethod("pubMethod", "()V", ClassFile.ACC_PUBLIC, true, 3, 4, 0),
                        new RawClass.RawMethod("pkgMethod", "()V", 0, true, 0, 0, 0),
                        new RawClass.RawMethod("privMethod", "()V", ClassFile.ACC_PUBLIC, true, 0, 0, 0),
                        new RawClass.RawMethod("statMethod", "()V", ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, true, 0, 0, 0),
                        new RawClass.RawMethod("pubMethod", "(I)V", ClassFile.ACC_PUBLIC | ClassFile.ACC_BRIDGE | ClassFile.ACC_SYNTHETIC, true, 0, 1, 0)
                )
        );

        RawClass childOtherPkg = new RawClass(
                "com/other/ForeignChild",
                "com/example/Child",
                List.of(),
                ClassFile.ACC_PUBLIC,
                0,
                List.of(
                        new RawClass.RawMethod("pkgMethod", "()V", 0, true, 0, 0, 1),
                        new RawClass.RawMethod("pubMethod", "()V", ClassFile.ACC_PROTECTED, true, 0, 0, 0)
                )
        );

        RawClass marker = new RawClass("com/example/Marker", null, List.of(), ClassFile.ACC_INTERFACE, 0, List.of());

        MetricsCalculator calculator = new MetricsCalculator();
        List<ClassMetrics> metrics = calculator.calculateClasses(List.of(childOtherPkg, childSamePkg, base, marker));

        assertThat(metrics)
                .extracting(ClassMetrics::className)
                .containsExactly("com.example.Base", "com.example.Child", "com.example.Marker", "com.other.ForeignChild");

        ClassMetrics childMetrics = metrics.get(1);
        assertThat(childMetrics.inheritanceDepth()).isEqualTo(1);
        assertThat(childMetrics.declaredFieldsCount()).isEqualTo(2);
        assertThat(childMetrics.overriddenMethodsCount()).isEqualTo(2);
        assertThat(childMetrics.abc().assignments()).isEqualTo(3);
        assertThat(childMetrics.abc().branches()).isEqualTo(6);
        assertThat(childMetrics.abc().conditions()).isEqualTo(0);
        assertThat(childMetrics.abc().abc()).isCloseTo(Math.sqrt(45.0), within(1e-9));

        ClassMetrics foreignMetrics = metrics.get(3);
        assertThat(foreignMetrics.inheritanceDepth()).isEqualTo(2);
        assertThat(foreignMetrics.overriddenMethodsCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Не должен зацикливаться при циклическом наследовании в графе")
    void calculateClasses_shouldHandleCyclesSafely() {
        RawClass first = new RawClass("a/CycleA", "a/CycleB", List.of(), ClassFile.ACC_PUBLIC, 0, List.of());
        RawClass second = new RawClass("a/CycleB", "a/CycleA", List.of(), ClassFile.ACC_PUBLIC, 0, List.of());

        MetricsCalculator calculator = new MetricsCalculator();
        List<ClassMetrics> metrics = calculator.calculateClasses(List.of(first, second));

        assertThat(metrics).hasSize(2);
        assertThat(metrics)
                .extracting(ClassMetrics::inheritanceDepth)
                .containsOnly(1);
    }

    @Test
    @DisplayName("Корректно считает вложенность длинных циклов")
    void calculateClasses_shouldHandleLongCycles() {
        RawClass first = new RawClass("a/CycleA", "a/CycleB", List.of(), ClassFile.ACC_PUBLIC, 0, List.of());
        RawClass second = new RawClass("a/CycleB", "a/CycleC", List.of(), ClassFile.ACC_PUBLIC, 0, List.of());
        RawClass third = new RawClass("a/CycleC", "a/CycleA", List.of(), ClassFile.ACC_PUBLIC, 0, List.of());

        MetricsCalculator calculator = new MetricsCalculator();
        List<ClassMetrics> metrics = calculator.calculateClasses(List.of(first, second, third));

        assertThat(metrics).hasSize(3);
        assertThat(metrics)
                .extracting(ClassMetrics::inheritanceDepth)
                .containsOnly(2);
    }

    @Test
    @DisplayName("Корректно считает классы наследующие циклы")
    void calculateClasses_shouldHandleCycleInheritor() {
        RawClass first = new RawClass("a/CycleA", "a/CycleB", List.of(), ClassFile.ACC_PUBLIC, 0, List.of());
        RawClass second = new RawClass("a/CycleB", "a/CycleA", List.of(), ClassFile.ACC_PUBLIC, 0, List.of());
        RawClass third = new RawClass("a/CycleC", "a/CycleA", List.of(), ClassFile.ACC_PUBLIC, 0, List.of());

        MetricsCalculator calculator = new MetricsCalculator();
        List<ClassMetrics> metrics = calculator.calculateClasses(List.of(third, first, second));

        assertThat(metrics).hasSize(3);
        assertThat(metrics)
                .extracting(ClassMetrics::inheritanceDepth)
                .containsExactly(1, 1, 2);
    }
}