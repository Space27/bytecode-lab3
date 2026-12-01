package org.example.coverage;

import org.example.sample.CoverageSampleTarget;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Интеграционные тесты CoverageAgent")
class CoverageAgentIntegrationTest {

    private record ProcessResult(int exitCode, String output) {
    }

    private static Path resolveAgentJar() {
        String configured = System.getProperty("coverage.agent.jar", "build/libs/coverage-agent-1.0.jar");
        return Path.of(configured).toAbsolutePath();
    }

    private static ProcessResult runTargetWithAgent(String agentArgs, String... appArgs) throws Exception {
        String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String isolatedClasspath = Path.of(
                CoverageSampleTarget.class.getProtectionDomain().getCodeSource().getLocation().toURI()
        ).toString();

        List<String> command = new ArrayList<>();
        command.add(javaBin);
        command.add("-javaagent:" + resolveAgentJar() + "=" + agentArgs);
        command.add("-cp");
        command.add(isolatedClasspath);
        command.add(CoverageSampleTarget.class.getName());
        command.addAll(List.of(appArgs));

        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        return new ProcessResult(exitCode, output);
    }

    @Test
    @DisplayName("Агент с фильтром пакета должен отслеживать выполненные и невыполненные строки")
    void agentWithPackageInclude_shouldRecordCoveredAndMissedLines(@TempDir Path tempDir) throws Exception {
        Path reportPath = tempDir.resolve("coverage.json");

        ProcessResult res = runTargetWithAgent(
                "includes=org.example.sample,output=" + reportPath.toAbsolutePath(),
                "5"
        );

        assertThat(res.exitCode()).as("Вывод процесса:\n%s", res.output()).isZero();
        assertThat(reportPath).exists().isRegularFile();

        CoverageReport report = JsonMapper.builder()
                .build()
                .readValue(reportPath.toFile(), CoverageReport.class);

        assertThat(report.classes()).hasSize(1);
        CoverageReport.ClassCoverage cls = report.classes().getFirst();

        assertThat(cls.name()).isEqualTo(CoverageSampleTarget.class.getName());
        assertThat(cls.source()).isEqualTo("CoverageSampleTarget.java");
        assertThat(cls.covered()).isEqualTo(cls.coveredLines().size());
        assertThat(cls.covered() + cls.missedLines().size()).isEqualTo(cls.lines());
        assertThat(cls.percent()).isGreaterThan(0.0).isLessThan(100.0);

        assertThat(cls.coveredLines()).contains(CoverageSampleTarget.POSITIVE_BRANCH_LINE);
        assertThat(cls.missedLines()).contains(
                CoverageSampleTarget.NEGATIVE_BRANCH_LINE,
                CoverageSampleTarget.UNUSED_METHOD_LINE
        );
    }

    @Test
    @DisplayName("Агент с фильтром конкретного класса должен поддерживать i/o и фиксировать ветку else")
    void agentWithExactClassInclude_shouldRecordNegativeBranch(@TempDir Path tempDir) throws Exception {
        Path reportPath = tempDir.resolve("exact-class.json");

        ProcessResult res = runTargetWithAgent(
                "i=" + CoverageSampleTarget.class.getName() + ",o=" + reportPath.toAbsolutePath(),
                "-3"
        );

        assertThat(res.exitCode()).as("Вывод процесса:\n%s", res.output()).isZero();
        assertThat(reportPath).exists().isRegularFile();

        CoverageReport report = JsonMapper.builder()
                .build()
                .readValue(reportPath.toFile(), CoverageReport.class);

        assertThat(report.classes()).hasSize(1);
        CoverageReport.ClassCoverage cls = report.classes().getFirst();

        assertThat(cls.coveredLines()).contains(CoverageSampleTarget.NEGATIVE_BRANCH_LINE);
        assertThat(cls.missedLines()).contains(
                CoverageSampleTarget.POSITIVE_BRANCH_LINE,
                CoverageSampleTarget.UNUSED_METHOD_LINE
        );
    }
}
