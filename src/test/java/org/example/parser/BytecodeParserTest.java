package org.example.parser;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Тесты парсеров байткода")
class BytecodeParserTest {

    private interface SampleContract {

        void abstractMethod();

        default int defaultMethod(int x) {
            return x > 0 ? x : -x;
        }
    }

    private byte[] loadClassBytes(Class<?> type) throws IOException {
        String resourcePath = type.getName().replace('.', '/') + ".class";
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            assertThat(in).as("Ресурс класса %s", resourcePath).isNotNull();
            return in.readAllBytes();
        }
    }

    @Test
    @DisplayName("AsmBytecodeParser и ClassFileBytecodeParser должны давать одинаковый RawClass")
    void parsers_shouldProduceIdenticalRawClassForRealClass() throws IOException {
        byte[] bytes = loadClassBytes(BytecodeParserTest.class);

        RawClass asmResult = new AsmBytecodeParser().parseClass(bytes);
        RawClass classFileResult = new ClassFileBytecodeParser().parseClass(bytes);

        assertThat(classFileResult).isEqualTo(asmResult);
        assertThat(classFileResult.methods())
                .extracting(RawClass.RawMethod::hasCode)
                .contains(true);
    }

    @Test
    @DisplayName("Метод интерфейса без кода должен иметь hasCode = false в обоих парсерах")
    void parsers_shouldDetectMissingCodeOnInterfaceMethod() throws IOException {
        byte[] bytes = loadClassBytes(SampleContract.class);

        RawClass asmResult = new AsmBytecodeParser().parseClass(bytes);
        RawClass classFileResult = new ClassFileBytecodeParser().parseClass(bytes);

        assertThat(classFileResult).isEqualTo(asmResult);

        RawClass.RawMethod abstractMethod = classFileResult.methods().stream()
                .filter(m -> m.name().equals("abstractMethod"))
                .findFirst()
                .orElseThrow();
        RawClass.RawMethod defaultMethod = classFileResult.methods().stream()
                .filter(m -> m.name().equals("defaultMethod"))
                .findFirst()
                .orElseThrow();

        assertThat(abstractMethod.hasCode()).isFalse();
        assertThat(defaultMethod.hasCode()).isTrue();
    }

    private enum SampleEnum {
        A, B
    }

    private record SampleRecord(int id, String name) {
    }

    @Test
    @DisplayName("Оба парсера должны корректно разбирать enum и record классы")
    void parsers_shouldHandleEnumAndRecordClasses() throws IOException {
        for (Class<?> type : List.of(SampleEnum.class, SampleRecord.class)) {
            byte[] bytes = loadClassBytes(type);
            RawClass asmResult = new AsmBytecodeParser().parseClass(bytes);
            RawClass classFileResult = new ClassFileBytecodeParser().parseClass(bytes);

            assertThat(classFileResult).isEqualTo(asmResult);
            assertThat(asmResult.fieldCount()).isGreaterThan(0);
        }
    }
}
