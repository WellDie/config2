package ru.mirea.cargograph;

import java.nio.file.Files;
import java.nio.file.Path;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.Map;

public record Options(
        String packageName,
        String repository,
        boolean testMode,
        Path testRepository,
        Path outputFile) {

    private static final Set<String> FLAGS = Set.of("--test");
    private static final Map<String, String> VALUE_OPTIONS = Map.of(
            "--package", "package", "-p", "package",
            "--repository", "repository", "-r", "repository",
            "--repo-file", "repo-file", "--output", "output", "-o", "output");

    public static Options parse(String[] args) {
        Map<String, String> values = new LinkedHashMap<>();
        Set<String> enabled = new java.util.HashSet<>();
        for (int index = 0; index < args.length; index++) {
            String argument = args[index];
            if (FLAGS.contains(argument)) {
                if (!enabled.add(argument)) throw duplicateOption(argument);
            } else {
                putValue(values, argument, args, ++index);
            }
        }
        return validate(values, enabled.contains("--test"));
    }

    private static void putValue(Map<String, String> values, String argument, String[] args, int index) {
        String key = VALUE_OPTIONS.get(argument);
        if (key == null) throw new IllegalArgumentException("Неизвестный параметр: " + argument);
        if (index >= args.length || args[index].startsWith("--")) {
            throw new IllegalArgumentException(
                    "Для параметра " + argument + " не задано значение.");
        }
        if (values.putIfAbsent(key, args[index]) != null) throw duplicateOption(argument);
    }

    private static IllegalArgumentException duplicateOption(String argument) {
        return new IllegalArgumentException("Параметр задан повторно: " + argument);
    }

    private static Options validate(Map<String, String> values,
                                    boolean test) {
        String name = required(values, "package");
        if (!name.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Некорректное имя пакета: " + name);
        }
        Path output = outputPath(values.getOrDefault("output", "output/dependency-graph.svg"));
        if (test) return validateTestMode(name, values, output);
        String repository = required(values, "repository");
        validateRepositoryUrl(repository);
        if (values.containsKey("repo-file")) throw new IllegalArgumentException(
                "--repo-file используется только вместе с --test.");
        return new Options(name, repository, false, null, output);
    }

    private static Path outputPath(String value) {
        Path output = Path.of(value);
        if (output.getFileName() == null || !output.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".svg")) {
            throw new IllegalArgumentException(
                    "Файл результата должен иметь расширение .svg");
        }
        if (Files.isDirectory(output)) {
            throw new IllegalArgumentException("Путь к SVG указывает на каталог: " + output);
        }
        return output;
    }

    private static Options validateTestMode(String name,
                                            Map<String, String> values,
                                            Path output) {
        if (values.containsKey("repository")) throw new IllegalArgumentException(
                "В тестовом режиме используйте --repo-file, а не --repository.");
        if (!name.matches("[A-Z]+")) {
            throw new IllegalArgumentException(
                    "Имя тестового пакета задаётся "
                            + "заглавными латинскими буквами.");
        }
        Path file = Path.of(required(values, "repo-file"));
        if (!Files.isRegularFile(file) || !Files.isReadable(file)) {
            throw new IllegalArgumentException("Файл тестового репозитория не найден "
                    + "или недоступен: " + file);
        }
        return new Options(name, "<тестовый репозиторий>", true, file, output);
    }

    private static String required(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Не задан обязательный параметр: --" + key);
        }
        return value;
    }

    private static void validateRepositoryUrl(String value) {
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Некорректный URL репозитория: " + value, ex);
        }
        if (!isHttp(uri.getScheme()) || uri.getHost() == null) {
            throw new IllegalArgumentException("Ожидался HTTP(S) URL репозитория: " + value);
        }
    }

    private static boolean isHttp(String scheme) {
        return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
    }

    public void printConfiguration() {
        System.out.println("Параметры запуска:");
        System.out.println("package=" + packageName);
        System.out.println("repository=" + repository);
        System.out.println("testMode=" + testMode);
        System.out.println("repoFile=" + (testRepository == null ? "<не задан>" : testRepository));
        System.out.println("output=" + outputFile);
    }
}
