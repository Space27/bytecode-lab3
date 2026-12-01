package org.example;

import io.github.kusoroadeolu.clique.Clique;
import io.github.kusoroadeolu.clique.style.Ink;
import org.example.model.JarReport;
import org.example.util.PathValidatorUtils;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.ExitCode;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.Callable;

@Command(
        name = "analyzer",
        version = "analyzer 1.0.0",
        description = "Анализирует байт-код внутри JAR-архива с помощью ASM или Class-File API.",
        sortOptions = false
)
public class AnalyzerCli implements Callable<Integer> {

    public enum ReaderApi {
        asm, classfile
    }

    @Parameters(
            index = "0",
            paramLabel = "<file.jar>",
            description = "Путь к анализируемому JAR-файлу"
    )
    private Path jarFile;

    @Option(
            names = {"-o", "--output"},
            arity = "0..1",
            fallbackValue = "",
            paramLabel = "[<report.json>]",
            description = "Сохранить отчет в JSON (если путь не указан: <jar-name>-report.json)"
    )
    private Path outputFile;

    @Option(
            names = {"-a", "--api"},
            defaultValue = "asm",
            description = "Анализатор байткода: ${COMPLETION-CANDIDATES} (по умолчанию: ${DEFAULT-VALUE})"
    )
    private ReaderApi api;

    @Option(
            names = {"-c", "--compare"},
            description = "Прогнать все API для сравнения"
    )
    private boolean compare;

    @Option(
            names = {"-q", "--quiet"},
            description = "Не печатать отчёт в консоль"
    )
    private boolean quiet;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Показать эту справку и выйти")
    boolean helpRequested;

    @Option(names = {"-V", "--version"}, versionHelp = true, description = "Показать версию программы и выйти")
    boolean versionRequested;

    @Override
    public Integer call() {
        Ink errorStyle = Clique.ink().red().bold();
        Ink accentStyle = Clique.ink().cyan().bold();
        Ink successStyle = Clique.ink().green().bold();

        Path validJar;
        Path resolvedOutput;
        try {
            validJar = PathValidatorUtils.validateAndResolveJar(jarFile);
            resolvedOutput = (outputFile != null)
                    ? PathValidatorUtils.resolveAndValidateOutput(validJar, outputFile)
                    : null;
        } catch (IllegalArgumentException e) {
            System.err.println(errorStyle.on("Ошибка: ") + e.getMessage());
            return ExitCode.USAGE;
        }

        if (quiet && resolvedOutput == null) {
            System.err.println(errorStyle.on("Ошибка: сохраните отчёт или включите вывод"));
            return ExitCode.USAGE;
        }

        JarAnalyzer jarAnalyzer = new JarAnalyzer();
        JsonReportWriter jsonWriter = new JsonReportWriter();
        ConsoleReportWriter consoleWriter = new ConsoleReportWriter();

        try {
            JarReport primaryReport;

            if (compare) {
                System.out.println(accentStyle.on(">>> ") + "Сравнение ASM и Class-File API для "
                        + PathValidatorUtils.toDisplayPath(validJar) + "...");

                JarReport asmReport = jarAnalyzer.analyze(validJar, ReaderApi.asm);
                long asmMillis = medianElapsedMillis(jarAnalyzer, validJar, ReaderApi.asm);

                JarReport classFileReport = jarAnalyzer.analyze(validJar, ReaderApi.classfile);
                long classFileMillis = medianElapsedMillis(jarAnalyzer, validJar, ReaderApi.classfile);

                primaryReport = (api == ReaderApi.classfile) ? classFileReport : asmReport;

                if (!quiet) {
                    consoleWriter.printComparison(asmReport, asmMillis, classFileReport, classFileMillis);
                }
            } else {
                System.out.println(accentStyle.on(">>> ") + "Анализ "
                        + PathValidatorUtils.toDisplayPath(validJar) + " через API: " + api + "...");

                primaryReport = jarAnalyzer.analyze(validJar, api);

                if (!quiet) {
                    consoleWriter.printSingle(primaryReport);
                }
            }

            if (resolvedOutput != null) {
                jsonWriter.write(primaryReport, resolvedOutput);
                System.out.println("\n" + successStyle.on("Отчёт сохранён в: ")
                        + PathValidatorUtils.toDisplayPath(resolvedOutput));
            }

            return ExitCode.OK;
        } catch (IOException e) {
            System.err.println(errorStyle.on("Ошибка ввода-вывода: ") + e.getMessage());
            return ExitCode.SOFTWARE;
        } catch (RuntimeException e) {
            System.err.println(errorStyle.on("Ошибка выполнения: ") + e.getMessage());
            return ExitCode.SOFTWARE;
        }
    }

    private long medianElapsedMillis(JarAnalyzer jarAnalyzer, Path jarPath, ReaderApi readerApi) throws IOException {
        long[] durationsNanos = new long[5];
        for (int i = 0; i < durationsNanos.length; ++i) {
            long start = System.nanoTime();
            jarAnalyzer.analyze(jarPath, readerApi);
            durationsNanos[i] = System.nanoTime() - start;
        }

        Arrays.sort(durationsNanos);
        int mid = durationsNanos.length / 2;
        long medianNanos = (durationsNanos.length % 2 == 0)
                ? (durationsNanos[mid - 1] + durationsNanos[mid]) / 2L
                : durationsNanos[mid];

        return medianNanos / 1_000_000L;
    }

    static void main(String[] args) {
        int exitCode = new CommandLine(new AnalyzerCli())
                .setOut(new PrintWriter(new OutputStreamWriter(System.out, System.out.charset()), true))
                .setErr(new PrintWriter(new OutputStreamWriter(System.err, System.err.charset()), true))
                .setCaseInsensitiveEnumValuesAllowed(true)
                .execute(args);
        System.exit(exitCode);
    }
}
