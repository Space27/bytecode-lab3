package org.example;

import org.example.model.ClassMetrics;
import org.example.model.JarReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@DisplayName("Интеграционные тесты JarAnalyzer на примерах JAR")
class JarAnalyzerIntegrationTest {

    private final JarAnalyzer analyzer = new JarAnalyzer();

    @ParameterizedTest
    @ValueSource(strings = {
            "src/main/resources/sample.jar",
            "src/main/resources/guava.jar",
            "src/main/resources/fescar.jar"
    })
    @DisplayName("ASM и Class-File API должны давать идентичные метрики")
    void asmAndClassFileApis_shouldProduceIdenticalReports(String jarPathStr) throws IOException {
        Path jarPath = Path.of(jarPathStr);

        JarReport asmReport = analyzer.analyze(jarPath, AnalyzerCli.ReaderApi.asm);
        JarReport classFileReport = analyzer.analyze(jarPath, AnalyzerCli.ReaderApi.classfile);

        assertThat(classFileReport.project()).isEqualTo(asmReport.project());
        assertThat(classFileReport.classes()).isEqualTo(asmReport.classes());
        assertThat(asmReport.classes()).hasSize(asmReport.project().analyzedClassesCount());
    }

    @Test
    @DisplayName("Метрики sample.jar должны точно соответствовать исходнику sample.kt")
    void sampleJar_shouldMatchExpectedMetrics() throws IOException {
        JarReport report = analyzer.analyze(Path.of("src/main/resources/sample.jar"), AnalyzerCli.ReaderApi.asm);

        assertThat(report.project().analyzedClassesCount()).isEqualTo(8);
        assertThat(report.classes())
                .extracting(ClassMetrics::className)
                .containsExactly("AKt", "P1", "P2", "P3", "P4", "Point", "X", "YImpl");

        assertThat(report.project().maxInheritanceDepth()).isEqualTo(1);
        assertThat(report.project().avgInheritanceDepth()).isCloseTo(5.0 / 8.0, within(1e-9));

        assertThat(report.project().avgOverriddenMethods()).isCloseTo(6.0 / 8.0, within(1e-9));

        assertThat(report.project().avgDeclaredFields()).isCloseTo(7.0 / 8.0, within(1e-9));
    }
}
