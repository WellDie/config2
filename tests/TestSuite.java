package ru.mirea.cargograph;

import java.util.List;

public final class TestSuite {
    private int passed;

    public static void main(String[] args) throws Exception {
        new TestSuite().runAll();
    }

    private void runAll() throws Exception {
        testCommandLineValidation();
        testCargoManifestParsing();
        testNestedCargoManifestParsing();
        System.out.println("Успешно пройдено проверок: " + passed);
    }

    private void testCommandLineValidation() {
        expectError(() -> Options.parse(new String[]{"--repository", "https://example.org"}),
                "имя пакета обязательно");
        expectError(() -> Options.parse(new String[]{"-p", "A", "-p", "B"}),
                "повторное имя пакета");
        expectError(() -> Options.parse(new String[]{"-p", "A", "--test", "--test"}),
                "повторный флаг --test");
        expectError(() -> Options.parse(new String[]{"-p", "A", "--repo-file", "test-repo/graph.txt",
                "--repository", "https://example.org"}), "путь к графу требует флаг --test");
        Options options = Options.parse(new String[]{"--package", "A", "--test",
                "--repo-file", "test-repo/graph.txt", "--output", "test.svg"});
        check(options.testMode() && options.packageName().equals("A"),
                "параметры тестового режима");
        expectError(() -> Options.parse(new String[]{"--package", "A", "--test"}),
                "пропущен путь к тестовому графу");
        expectError(() -> Options.parse(new String[]{"--package", "A"}),
                "пропущен адрес репозитория");
        expectError(() -> Options.parse(new String[]{"--package", "bad name",
                "--repository", "https://example.org"}), "недопустимое имя пакета");
        expectError(() -> Options.parse(new String[]{"--package", "A",
                "--repository", "wrong-url"}), "некорректный URL");
        expectError(() -> Options.parse(new String[]{"--package", "A", "--test",
                "--repo-file", "missing-graph.txt"}), "файл тестового графа отсутствует");
        expectError(() -> Options.parse(new String[]{"--package", "A", "--test",
                "--repo-file", "test-repo/graph.txt", "--output", "graph.png"}),
                "недопустимое расширение файла SVG");
        expectError(() -> Options.parse(new String[]{"--package", "A", "--unknown"}),
                "неизвестный параметр");
    }

    private void expectError(Runnable action, String description) {
        try {
            action.run();
            throw new AssertionError("Ожидалась ошибка: " + description);
        } catch (IllegalArgumentException expected) {
            check(true, description);
        }
    }

    private void testCargoManifestParsing() {
        String text = "[package]\nname = \"demo\"\nversion = \"0.1.0\"\n"
                + "[dependencies]\nserde = \"^1.0\"\n"
                + "smallvec = { version = \"1.13\", optional = true }\n"
                + "[dev-dependencies]\npretty_assertions = \"1\"\n";
        CargoManifest manifest = new CargoTomlParser().parse(text, "demo");
        check(manifest.name().equals("demo"), "имя пакета Cargo");
        check(manifest.dependencies().stream().map(DependencySpec::name).toList()
                .equals(List.of("serde", "smallvec", "pretty_assertions")),
                "обычная, необязательная и dev-зависимости прочитаны");
        check(manifest.dependencies().stream().anyMatch(DependencySpec::optional),
                "признак optional сохранён");
    }

    private void testNestedCargoManifestParsing() {
        String text = "[package]\nname = \"nested\"\nversion = \"1.0.0\"\n"
                + "[dependencies.alpha]\nversion = \"^2.0\"\n"
                + "default-features = false\n"
                + "[build-dependencies]\nbindgen = \"0.69\"\n";
        CargoManifest manifest = new CargoTomlParser().parse(text, "nested");
        check(manifest.dependencies().stream().map(DependencySpec::name).toList()
                .containsAll(List.of("bindgen", "alpha")),
                "таблицы вложенных и сборочных зависимостей");
        check(manifest.dependencies().stream().anyMatch(
                item -> item.name().equals("alpha") && item.versionRequirement().equals("^2.0")),
                "ограничение версии во вложенной таблице");
    }

    private void check(boolean condition, String description) {
        if (!condition) throw new AssertionError("Тест не пройден: " + description);
        passed++;
        System.out.println("[OK] " + description);
    }
}
