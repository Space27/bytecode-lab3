package org.example;

import org.example.model.ClassMetrics;
import org.example.model.JarReport;
import org.example.model.MetricsCalculator;
import org.example.parser.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public class JarAnalyzer {

    private static final Map<AnalyzerCli.ReaderApi, BytecodeParser> parsers = Map.of(
            AnalyzerCli.ReaderApi.asm, new AsmBytecodeParser(),
            AnalyzerCli.ReaderApi.classfile, new ClassFileBytecodeParser());

    private final JarParser jarParser;
    private final MetricsCalculator metricsCalculator;

    public JarAnalyzer() {
        this.jarParser = new JarParser();
        this.metricsCalculator = new MetricsCalculator();
    }

    public JarReport analyze(Path jarPath, AnalyzerCli.ReaderApi readerApi) throws IOException {
        BytecodeParser parser = parsers.get(readerApi);
        List<RawClass> rawClasses = jarParser.parseJar(jarPath, parser);
        List<ClassMetrics> classMetrics = metricsCalculator.calculateClasses(rawClasses);
        return JarReport.of(jarPath.getFileName().toString(), readerApi.name(), classMetrics);
    }
}
