package org.example;

import org.example.model.JarReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Тесты CLI")
class AnalyzerCliTest {

    private record ExecutionResult(int exitCode, String out, String err) {
    }

    private ExecutionResult executeCli(String... args) {
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();

        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;

        try (PrintStream psOut = new PrintStream(outBytes, true, StandardCharsets.UTF_8);
             PrintStream psErr = new PrintStream(errBytes, true, StandardCharsets.UTF_8)) {

            System.setOut(psOut);
            System.setErr(psErr);

            CommandLine cmd = new CommandLine(new AnalyzerCli()).setCaseInsensitiveEnumValuesAllowed(true);

            int exitCode = cmd.execute(args);
            return new ExecutionResult(
                    exitCode,
                    outBytes.toString(StandardCharsets.UTF_8),
                    errBytes.toString(StandardCharsets.UTF_8)
            );
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
    }

    private Path createEmptyJar(Path target) throws Exception {
        try (JarOutputStream ignored = new JarOutputStream(Files.newOutputStream(target))) {
        }
        return target;
    }


    @Test
    @DisplayName("-h должен печатать все команды и опции")
    void help_shouldPrintAllParams() {
        ExecutionResult res = executeCli("-h");

        assertThat(res.exitCode()).isEqualTo(CommandLine.ExitCode.OK);
        assertThat(res.out())
                .contains("Usage: analyzer")
                .contains("--api")
                .contains("--output")
                .contains("--compare")
                .contains("--quiet");
    }

    @Test
    @DisplayName("-V должен выводить версию приложения")
    void version_shouldPrintVersion() {
        ExecutionResult res = executeCli("-V");

        assertThat(res.exitCode()).isEqualTo(CommandLine.ExitCode.OK);
        assertThat(res.out()).isNotBlank();
    }

    @Test
    @DisplayName("Запуск без обязательного <file.jar> должен возвращать ошибку USAGE")
    void missingJarParam_shouldFailWithUsage() {
        ExecutionResult res = executeCli();

        assertThat(res.exitCode()).isEqualTo(CommandLine.ExitCode.USAGE);
        assertThat(res.err()).contains("Missing required parameter: '<file.jar>'");
    }

    @Test
    @DisplayName("Невалидное значение --api должно завершать работу с кодом USAGE")
    void invalidApiParam_shouldTerminateApp() {
        ExecutionResult res = executeCli("dummy.jar", "--api", "invalid_api");

        assertThat(res.exitCode()).isEqualTo(CommandLine.ExitCode.USAGE);
        assertThat(res.err()).contains("Invalid value for option '--api'");
    }

    @Test
    @DisplayName("Несуществующий JAR-файл должен возвращать ошибку")
    void nonExistentJar_shouldReturnError(@TempDir Path tempDir) {
        Path missingJar = tempDir.resolve("does-not-exist.jar");

        ExecutionResult res = executeCli(missingJar.toString());

        assertThat(res.exitCode()).isNotEqualTo(CommandLine.ExitCode.OK);
    }

    @Test
    @DisplayName("--api должен принимать значения в любом регистре (CLASSFILE / classfile)")
    void apiOption_shouldBeCaseInsensitive(@TempDir Path tempDir) throws Exception {
        Path fakeJar = createEmptyJar(tempDir.resolve("sample.jar"));

        ExecutionResult res = executeCli(fakeJar.toString(), "--api", "CLASSFILE");

        assertThat(res.exitCode()).isEqualTo(CommandLine.ExitCode.OK);
    }

    @Test
    @DisplayName("Флаг --compare должен успешно запускать режим сравнения")
    void compareFlag_shouldRunComparisonMode(@TempDir Path tempDir) throws Exception {
        Path fakeJar = createEmptyJar(tempDir.resolve("sample.jar"));

        ExecutionResult res = executeCli(fakeJar.toString(), "--compare");

        assertThat(res.exitCode()).isEqualTo(CommandLine.ExitCode.OK);
    }

    @Test
    @DisplayName("Запуск без флага -o не должен создавать JSON-файл")
    void withoutOutputOption_shouldNotCreateJsonFile(@TempDir Path tempDir) throws Exception {
        Path fakeJar = createEmptyJar(tempDir.resolve("sample.jar"));

        ExecutionResult res = executeCli(fakeJar.toString());

        assertThat(res.exitCode()).isEqualTo(CommandLine.ExitCode.OK);
        assertThat(tempDir.resolve("sample-report.json")).doesNotExist();
    }

    @Test
    @DisplayName("Флаг -o с явным путем должен сохранять валидный JSON-отчет по указанному пути")
    void outputOptionWithExplicitPath_shouldSucceed(@TempDir Path tempDir) throws Exception {
        Path fakeJar = createEmptyJar(tempDir.resolve("sample.jar"));
        Path customReport = tempDir.resolve("custom-out.json");

        ExecutionResult res = executeCli(fakeJar.toString(), "-o", customReport.toString());

        assertThat(res.exitCode()).isEqualTo(CommandLine.ExitCode.OK);
        assertThat(customReport).exists().isRegularFile();

        JarReport parsed = JsonMapper.builder().build().readValue(customReport.toFile(), JarReport.class);
        assertThat(parsed.jarFile()).isEqualTo("sample.jar");
        assertThat(parsed.project().analyzedClassesCount()).isZero();
    }

    @Test
    @DisplayName("Флаг -o без аргумента (fallbackValue) должен создавать <jar-name>-report.json")
    void outputOptionWithoutArg_shouldUseDefaultName(@TempDir Path tempDir) throws Exception {
        Path fakeJar = createEmptyJar(tempDir.resolve("sample.jar"));

        ExecutionResult res = executeCli(fakeJar.toString(), "-o");

        assertThat(res.exitCode()).isEqualTo(CommandLine.ExitCode.OK);
        Path defaultReport = tempDir.resolve("sample-report.json");
        assertThat(defaultReport).exists().isRegularFile();

        JarReport parsed = JsonMapper.builder().build().readValue(defaultReport.toFile(), JarReport.class);
        assertThat(parsed.jarFile()).isEqualTo("sample.jar");
    }

    @Test
    @DisplayName("Флаг --quiet не должен печатать таблицу отчета, но должен сохранять JSON")
    void quietFlag_shouldSuppressReportTableAndSaveJson(@TempDir Path tempDir) throws Exception {
        Path fakeJar = createEmptyJar(tempDir.resolve("sample.jar"));
        Path reportPath = tempDir.resolve("quiet-report.json");

        ExecutionResult res = executeCli(fakeJar.toString(), "-q", "-o", reportPath.toString());

        assertThat(res.exitCode()).isEqualTo(CommandLine.ExitCode.OK);
        assertThat(res.out()).doesNotContain("Проанализировано классов");
        assertThat(reportPath).exists().isRegularFile();
    }
}
