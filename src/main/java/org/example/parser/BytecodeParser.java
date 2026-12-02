package org.example.parser;

public interface BytecodeParser {

    RawClass parseClass(byte[] classBytes);
}
