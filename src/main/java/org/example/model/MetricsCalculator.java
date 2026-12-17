package org.example.model;

import org.example.parser.RawClass;

import java.lang.classfile.ClassFile;
import java.util.*;

public class MetricsCalculator {

    public List<ClassMetrics> calculateClasses(List<RawClass> rawClasses) {
        Map<String, RawClass> byName = new LinkedHashMap<>(rawClasses.size());
        rawClasses.forEach(rc -> byName.put(rc.name(), rc));

        Map<String, Integer> depthCache = new HashMap<>(rawClasses.size());
        List<ClassMetrics> result = new ArrayList<>(rawClasses.size());

        for (RawClass rc : rawClasses) {
            if ((rc.access() & ClassFile.ACC_INTERFACE) != 0) {
                continue;
            }

            int depth = inheritanceDepth(rc.name(), byName, depthCache, new ArrayList<>());
            int overrides = countOverriddenMethods(rc, byName);

            int a = 0, b = 0, c = 0;
            for (RawClass.RawMethod m : rc.methods()) {
                a += m.assignments();
                b += m.branches();
                c += m.conditions();
            }

            result.add(new ClassMetrics(
                    rc.name().replace('/', '.'),
                    rc.superName() != null ? rc.superName().replace('/', '.') : null,
                    rc.interfaces().stream().map(i -> i.replace('/', '.')).toList(),
                    depth,
                    rc.fieldCount(),
                    overrides,
                    AbcMetrics.of(a, b, c)
            ));
        }

        result.sort(Comparator.comparing(ClassMetrics::className));
        return result;
    }

    private int inheritanceDepth(String className,
                                 Map<String, RawClass> byName,
                                 Map<String, Integer> cache,
                                 List<String> path) {
        Integer cached = cache.get(className);
        if (cached != null) {
            return cached;
        }

        int cycleStartIndex = path.indexOf(className);
        // Цикл (его быть не должно, но считаем глубину цикла как <длина_цикла> - 1)
        if (cycleStartIndex >= 0) {
            for (int i = cycleStartIndex; i < path.size(); ++i) {
                cache.put(path.get(i), path.size() - cycleStartIndex - 1);
            }
            return path.size() - cycleStartIndex - 1;
        }

        path.add(className);

        RawClass current = byName.get(className);
        int depth = 0;

        if (current != null && current.superName() != null && byName.containsKey(current.superName())) {
            int parentDepth = inheritanceDepth(current.superName(), byName, cache, path);
            depth = cache.getOrDefault(className, parentDepth + 1);
        }

        path.removeLast();
        cache.putIfAbsent(className, depth);

        return cache.get(className);
    }

    private int countOverriddenMethods(RawClass rc, Map<String, RawClass> byName) {
        List<RawClass> ancestors = collectAncestors(rc, byName);
        if (ancestors.isEmpty()) {
            return 0;
        }

        int count = 0;
        for (RawClass.RawMethod method : rc.methods()) {
            if (isExcludedFromOverrideCount(method)) {
                continue;
            }
            String paramDesc = paramDescriptor(method.desc());
            for (RawClass ancestor : ancestors) {
                if (isOverridable(ancestor, rc, method.name(), paramDesc)) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private static boolean isExcludedFromOverrideCount(RawClass.RawMethod method) {
        return method.name().startsWith("<")
                || (method.access()
                & (ClassFile.ACC_STATIC | ClassFile.ACC_PRIVATE | ClassFile.ACC_SYNTHETIC | ClassFile.ACC_BRIDGE)) != 0;
    }

    private static boolean isOverridable(RawClass ancestor, RawClass child, String name, String paramDesc) {
        for (RawClass.RawMethod m : ancestor.methods()) {
            if (!m.name().equals(name) || !paramDescriptor(m.desc()).equals(paramDesc) ||
                    (m.access() & (ClassFile.ACC_STATIC | ClassFile.ACC_PRIVATE | ClassFile.ACC_FINAL
                            | ClassFile.ACC_SYNTHETIC | ClassFile.ACC_BRIDGE)) != 0) {
                continue;
            }
            boolean packagePrivate = (m.access() & (ClassFile.ACC_PUBLIC | ClassFile.ACC_PROTECTED)) == 0;
            if (!packagePrivate || packageOf(ancestor.name()).equals(packageOf(child.name()))) {
                return true;
            }
        }
        return false;
    }

    private static String paramDescriptor(String methodDesc) {
        int end = methodDesc.indexOf(')');
        return end < 0 ? methodDesc : methodDesc.substring(0, end + 1);
    }

    private List<RawClass> collectAncestors(RawClass start, Map<String, RawClass> byName) {
        List<RawClass> result = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();

        if (start.superName() != null) {
            queue.add(start.superName());
        }
        queue.addAll(start.interfaces());

        while (!queue.isEmpty()) {
            String typeName = queue.poll();
            if (!visited.add(typeName)) {
                continue;
            }
            RawClass type = byName.get(typeName);
            if (type == null) {
                continue;
            }
            result.add(type);
            if (type.superName() != null) {
                queue.add(type.superName());
            }
            queue.addAll(type.interfaces());
        }

        return result;
    }

    private static String packageOf(String internalName) {
        int slash = internalName.lastIndexOf('/');
        return slash < 0 ? "" : internalName.substring(0, slash);
    }
}
