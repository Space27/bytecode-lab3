package org.example.parser;

import org.example.model.ClassMetrics;

import java.nio.file.Path;
import java.util.List;

public interface BytecodeParser {

    List<ClassMetrics> parseJar(Path jarPath);
}
