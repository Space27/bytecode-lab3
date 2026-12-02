package org.example.util;

import lombok.experimental.UtilityClass;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;
import java.util.zip.ZipException;

@UtilityClass
public class PathValidatorUtils {

    public Path validateAndResolveJar(Path jarFile) {
        if (jarFile == null) {
            throw new IllegalArgumentException("Не указан путь к JAR-файлу");
        }
        Path normalized = jarFile.toAbsolutePath().normalize();

        if (!Files.exists(normalized)) {
            throw new IllegalArgumentException("JAR файл не найден: " + normalized);
        } else if (!Files.isRegularFile(normalized)) {
            throw new IllegalArgumentException("Указанный путь не является файлом: " + normalized);
        } else if (!Files.isReadable(normalized)) {
            throw new IllegalArgumentException("Нет прав на чтение JAR файла: " + normalized);
        }

        try (JarFile ignored = new JarFile(normalized.toFile())) {
            return normalized;
        } catch (ZipException e) {
            throw new IllegalArgumentException("Файл повреждён или не является корректным JAR/ZIP-архивом: " + normalized, e);
        } catch (IOException e) {
            throw new IllegalArgumentException("Ошибка ввода-вывода при открытии JAR файла: " + normalized, e);
        }
    }

    public Path resolveAndValidateOutput(Path jarFile, Path outputOption) {
        Path baseJar = jarFile.toAbsolutePath().normalize();
        String jarName = baseJar.getFileName().toString();
        String baseName = jarName.endsWith(".jar") ? jarName.substring(0, jarName.length() - 4) : jarName;
        String defaultReportName = baseName + "-report.json";

        Path target;
        if (outputOption == null || outputOption.toString().isBlank()) {
            Path parentDir = baseJar.getParent();
            target = (parentDir != null) ? parentDir.resolve(defaultReportName) : Path.of(defaultReportName);
        } else {
            target = outputOption.toAbsolutePath().normalize();
            if (Files.exists(target) && Files.isDirectory(target)) {
                target = target.resolve(defaultReportName);
            }
        }

        if (Files.exists(target) && Files.isDirectory(target)) {
            throw new IllegalArgumentException("Путь отчёта указывает на директорию, а не на файл: " + target);
        } else if (Files.exists(target) && !Files.isWritable(target)) {
            throw new IllegalArgumentException("Нет прав на запись в файл отчёта: " + target);
        }

        Path existingAncestor = target.getParent();
        while (existingAncestor != null && !Files.exists(existingAncestor)) {
            existingAncestor = existingAncestor.getParent();
        }
        if (existingAncestor != null) {
            if (!Files.isDirectory(existingAncestor)) {
                throw new IllegalArgumentException("Один из элементов пути отчёта не является директорией: " + existingAncestor);
            } else if (!Files.isWritable(existingAncestor)) {
                throw new IllegalArgumentException("Нет прав на запись в директорию: " + existingAncestor);
            }
        }

        return target;
    }

    public Path toDisplayPath(Path target) {
        Path normalized = target.toAbsolutePath().normalize();
        Path workingDir = Path.of("").toAbsolutePath().normalize();
        return normalized.startsWith(workingDir) ? workingDir.relativize(normalized) : normalized;
    }
}
