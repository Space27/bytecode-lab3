package org.example.parser;

import java.util.List;

public record RawClass(
        String name,
        String superName,
        List<String> interfaces,
        int access,
        int fieldCount,
        List<RawMethod> methods
) {

    public record RawMethod(
            String name,
            String desc,
            int access,
            boolean hasCode,
            int assignments,
            int branches,
            int conditions
    ) {
    }
}
