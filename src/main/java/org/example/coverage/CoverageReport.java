package org.example.coverage;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public record CoverageReport(
        int lines,
        int covered,
        double percent,
        List<ClassCoverage> classes
) {

    public String toJson() {
        String classesJson = classes.stream()
                .map(ClassCoverage::toJson)
                .collect(Collectors.joining(", "));
        return String.format(Locale.ROOT, """
                {
                  "lines": %d,
                  "covered": %d,
                  "percent": %.1f,
                  "classes": [%s]
                }""", lines, covered, percent, classesJson);
    }

    public record ClassCoverage(
            String name,
            String source,
            int lines,
            int covered,
            double percent,
            List<Integer> coveredLines,
            List<Integer> missedLines
    ) {

        public String toJson() {
            String sourceJson = (source == null) ? "null" : "\"" + escapeJson(source) + "\"";
            return String.format(Locale.ROOT, """
                            {
                                "name" : "%s",
                                "source" : %s,
                                "lines" : %d,
                                "covered" : %d,
                                "percent" : %.1f,
                                "coveredLines" : %s,
                                "missedLines" : %s
                              }""",
                    escapeJson(name), sourceJson, lines, covered, percent,
                    formatIntList(coveredLines), formatIntList(missedLines));
        }
    }

    private static String formatIntList(List<Integer> list) {
        return list == null ? "[]" : list.toString();
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }
}

