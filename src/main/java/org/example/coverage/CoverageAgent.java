package org.example.coverage;

import lombok.experimental.UtilityClass;

import java.lang.instrument.Instrumentation;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@UtilityClass
public class CoverageAgent {

    private final String SELF = CoverageAgent.class.getPackageName().replace('.', '/') + "/";

    public void premain(String agentArgs, Instrumentation inst) {
        AgentConfig config = parseArgs(agentArgs);
        CoverageUtils.installReportCallback(config.output());
        inst.addTransformer(new CoverageClassFileTransformer(config.includes()));
    }

    private AgentConfig parseArgs(String agentArgs) {
        List<String> includes = new ArrayList<>();
        Path output = Path.of("coverage-report.json");

        if (agentArgs != null && !agentArgs.isBlank()) {
            for (String opt : agentArgs.split(",")) {
                if (opt.isBlank()) {
                    continue;
                }
                String[] keyVal = opt.split("=", 2);
                if (keyVal.length != 2) {
                    throw new IllegalArgumentException("Некорректный формат параметра (key=value): " + opt);
                }

                String key = keyVal[0].trim();
                String value = keyVal[1].trim();

                switch (key) {
                    case "i", "includes" -> {
                        for (String raw : value.split(":")) {
                            String normalized = raw.trim().replace('.', '/');
                            if (!normalized.isEmpty()) {
                                includes.add(normalized);
                            }
                        }
                    }
                    case "o", "output" -> {
                        if (value.isBlank()) {
                            throw new IllegalArgumentException("Путь в параметре " + key + " пустой");
                        }
                        output = Path.of(value.trim());
                    }
                    default -> throw new IllegalArgumentException("Неизвестный параметр: " + key);
                }
            }
        }

        if (includes.isEmpty()) {
            throw new IllegalArgumentException("Не задан обязательный параметр includes");
        }

        return new AgentConfig(includes, output);
    }

    boolean isAgentClass(String className) {
        return className.startsWith(SELF);
    }

    private record AgentConfig(List<String> includes, Path output) {
    }
}
