package org.example.coverage;

import lombok.experimental.UtilityClass;

import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@UtilityClass
public class CoverageUtils {

    private static final int PAGE_SHIFT = 12;
    private static final int LINES_PER_PAGE = 1 << PAGE_SHIFT;
    private static final int MAX_PAGES = 1 << 14;

    private final boolean[][] EXECUTED = new boolean[MAX_PAGES][];
    private final VarHandle EXECUTED_HANDLE = MethodHandles.arrayElementVarHandle(boolean[].class);
    private final List<Line> LINES = new ArrayList<>();

    public void hit(int id) {
        EXECUTED_HANDLE.setOpaque(EXECUTED[page(id)], slot(id), true);
    }

    synchronized int registerProbe(String className, String source, int lineNumber) {
        int id = LINES.size();
        if (EXECUTED[page(id)] == null) {
            EXECUTED[page(id)] = new boolean[LINES_PER_PAGE];
        }
        LINES.add(new Line(className, source, lineNumber));
        return id;
    }

    void installReportCallback(Path output) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            CoverageReport report = buildReport();
            printSummary(report);
            try {
                Path parent = output.toAbsolutePath().getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Files.writeString(output, report.toJson());
                System.out.println("Отчёт сохранён в " + output.toAbsolutePath());
            } catch (IOException e) {
                System.err.println("Ошибка в сохранении отчёта " + output + ": " + e.getMessage());
            }
        }, "coverage-agent-report-writer"));
    }

    private CoverageReport buildReport() {
        List<Line> snapshot;
        synchronized (CoverageUtils.class) {
            snapshot = List.copyOf(LINES);
        }

        Map<String, Map<Integer, Boolean>> byClass = new HashMap<>();
        Map<String, String> sources = new HashMap<>();

        for (int id = 0; id < snapshot.size(); ++id) {
            Line line = snapshot.get(id);
            boolean hit = (boolean) EXECUTED_HANDLE.getOpaque(EXECUTED[page(id)], slot(id));

            byClass.computeIfAbsent(line.className(), _ -> new HashMap<>())
                    .merge(line.lineNumber(), hit, Boolean::logicalOr);

            if (line.source() != null) {
                sources.put(line.className(), line.source());
            }
        }

        int total = 0;
        int covered = 0;
        List<CoverageReport.ClassCoverage> classReports = new ArrayList<>(byClass.size());

        for (var classEntry : byClass.entrySet()) {
            List<Integer> hitLines = new ArrayList<>();
            List<Integer> missedLines = new ArrayList<>();
            classEntry.getValue().forEach((line, hit) -> (hit ? hitLines : missedLines).add(line));

            hitLines.sort(null);
            missedLines.sort(null);

            int classLines = classEntry.getValue().size();
            int classCovered = hitLines.size();
            total += classLines;
            covered += classCovered;

            classReports.add(new CoverageReport.ClassCoverage(
                    classEntry.getKey().replace('/', '.'),
                    sources.get(classEntry.getKey()),
                    classLines,
                    classCovered,
                    percentOf(classCovered, classLines),
                    hitLines,
                    missedLines
            ));
        }

        classReports.sort(Comparator.comparing(CoverageReport.ClassCoverage::name));

        return new CoverageReport(total, covered, percentOf(covered, total), classReports);
    }


    private void printSummary(CoverageReport report) {
        StringBuilder text = new StringBuilder();
        for (CoverageReport.ClassCoverage cls : report.classes()) {
            text.append("  %-40s %4d/%-4d %5.1f%%%n".formatted(cls.name(), cls.covered(), cls.lines(), cls.percent()));
        }
        System.out.printf("Покрыто %d/%d строк (%.1f%%) в %d классах%n%s",
                report.covered(), report.lines(), report.percent(), report.classes().size(), text);
    }

    private double percentOf(int a, int b) {
        return b == 0 ? 0.0 : 100.0 * a / b;
    }

    private int page(int id) {
        return id >>> PAGE_SHIFT;
    }

    private int slot(int id) {
        return id & (LINES_PER_PAGE - 1);
    }

    private record Line(String className, String source, int lineNumber) {
    }
}
