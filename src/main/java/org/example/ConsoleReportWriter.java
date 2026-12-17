package org.example;

import io.github.kusoroadeolu.clique.Clique;
import io.github.kusoroadeolu.clique.components.Tree;
import io.github.kusoroadeolu.clique.style.Ink;
import org.example.model.AbcMetrics;
import org.example.model.ClassMetrics;
import org.example.model.JarReport;
import org.example.model.ProjectMetrics;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class ConsoleReportWriter {

    private final Ink headerStyle = Clique.ink().cyan().bold();
    private final Ink labelStyle = Clique.ink().bold();
    private final Ink okStyle = Clique.ink().green().bold();
    private final Ink warnStyle = Clique.ink().yellow().bold();

    public void printSingle(JarReport report) {
        ProjectMetrics p = report.project();
        AbcMetrics abc = p.projectAbc();

        System.out.println();
        System.out.println(headerStyle.on("Отчёт по JAR: %s [API: %s]"
                .formatted(report.jarFile(), report.analyzerApi())));

        var table = Clique.table()
                .headers(labelStyle.on("Метрика"), labelStyle.on("Значение"))
                .row("Проанализировано классов", String.valueOf(p.analyzedClassesCount()))
                .row("Макс. глубина наследования", String.valueOf(p.maxInheritanceDepth()))
                .row("Средняя глубина наследования", formatDouble(p.avgInheritanceDepth()))
                .row("Среднее переопределений", formatDouble(p.avgOverriddenMethods()))
                .row("Среднее полей", formatDouble(p.avgDeclaredFields()))
                .row("ABC (A / B / C)", abc.assignments() + " / " + abc.branches() + " / " + abc.conditions())
                .row("Суммарный ABC", formatDouble(abc.abc()));

        table.render();

        printPackageTree(report.jarFile(), report.classes());
    }

    public void printComparison(
            JarReport asmReport,
            long asmMillis,
            JarReport classFileReport,
            long classFileMillis
    ) {
        System.out.println();
        System.out.println(headerStyle.on("Сравнение отчётов ASM и Class-File API для " + asmReport.jarFile()));

        boolean sameProject = asmReport.project().equals(classFileReport.project());
        boolean sameClasses = asmReport.classes().equals(classFileReport.classes());

        if (sameProject && sameClasses) {
            System.out.println(okStyle.on("Отчёты идентичны: ") + "отчёты ASM и Class-File совпадают.");
        } else {
            System.out.println(warnStyle.on("Найдены расхождения между ASM и Class-File:"));
            if (!sameProject) {
                System.out.println("- Общие метрики:");
                System.out.println("    ASM:       " + asmReport.project());
                System.out.println("    Class-File: " + classFileReport.project());
            }
            if (!sameClasses) {
                printClassDiffs(asmReport.classes(), classFileReport.classes());
            }
        }

        System.out.println(labelStyle.on("Время выполнения: ASM = %d ms, Class-File = %d ms"
                .formatted(asmMillis, classFileMillis)));
    }

    private static void printClassDiffs(List<ClassMetrics> asmClasses, List<ClassMetrics> cfClasses) {
        Map<String, ClassMetrics> asmByName = asmClasses.stream()
                .collect(Collectors.toMap(ClassMetrics::className, c -> c));
        Map<String, ClassMetrics> cfByName = cfClasses.stream()
                .collect(Collectors.toMap(ClassMetrics::className, c -> c));

        for (String name : asmByName.keySet()) {
            ClassMetrics a = asmByName.get(name);
            ClassMetrics c = cfByName.get(name);
            if (!a.equals(c)) {
                System.out.println("- Класс " + name + ":");
                System.out.println("    ASM:       " + a);
                System.out.println("    Class-File: " + c);
            }
        }

        for (String name : cfByName.keySet()) {
            if (!asmByName.containsKey(name)) {
                System.out.println("- Только в Class-File: " + name + " -> " + cfByName.get(name));
            }
        }
    }

    public void printPackageTree(String jarName, List<ClassMetrics> classes) {
        if (classes.isEmpty()) {
            return;
        }

        System.out.println();
        System.out.println(headerStyle.on("Классы по пакетам:"));

        Map<String, Integer> maxLenByPkg = new HashMap<>();
        for (ClassMetrics cm : classes) {
            String fullName = cm.className();
            int lastDot = fullName.lastIndexOf('.');
            String pkg = lastDot < 0 ? "" : fullName.substring(0, lastDot);
            int simpleLen = fullName.length() - lastDot - 1;

            maxLenByPkg.merge(pkg, simpleLen, Math::max);
        }

        Tree root = Clique.tree(labelStyle.on(jarName));
        Map<String, Tree> nodesByPath = new HashMap<>();
        nodesByPath.put("", root);

        for (ClassMetrics cm : classes) {
            String fullName = cm.className();
            int lastDot = fullName.lastIndexOf('.');
            String pkg = lastDot < 0 ? "" : fullName.substring(0, lastDot);
            String simpleName = lastDot < 0 ? fullName : fullName.substring(lastDot + 1);

            Tree parentNode = getOrCreatePackageNode(root, nodesByPath, pkg);
            parentNode.add(formatClassSummary(simpleName, maxLenByPkg.get(pkg), cm));
        }

        root.render();
    }

    private static Tree getOrCreatePackageNode(Tree root, Map<String, Tree> nodesByPath, String pkg) {
        if (pkg.isEmpty()) {
            return root;
        }
        Tree existing = nodesByPath.get(pkg);
        if (existing != null) {
            return existing;
        }

        int lastDot = pkg.lastIndexOf('.');
        String parentPkg = lastDot < 0 ? "" : pkg.substring(0, lastDot);
        String segment = lastDot < 0 ? pkg : pkg.substring(lastDot + 1);

        Tree parent = getOrCreatePackageNode(root, nodesByPath, parentPkg);
        Tree created = parent.add(segment);
        nodesByPath.put(pkg, created);
        return created;
    }

    private static String formatClassSummary(String simpleName, int padWidth, ClassMetrics cm) {
        String format = "%-" + padWidth + "s (глубина=%d, поля=%d, переопределения=%d, ABC=%d/%d/%d=%.2f)";
        return format.formatted(simpleName,
                cm.inheritanceDepth(), cm.declaredFieldsCount(), cm.overriddenMethodsCount(), cm.abc().assignments(),
                cm.abc().branches(), cm.abc().conditions(), cm.abc().abc()
        );
    }

    private static String formatDouble(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
