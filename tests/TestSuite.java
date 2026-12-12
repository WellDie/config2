package ru.mirea.cargograph;

public final class TestSuite {
    private int passed;

    public static void main(String[] args) throws Exception {
        new TestSuite().runAll();
    }

    private void runAll() throws Exception {
        testCommandLineValidation();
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

    private void check(boolean condition, String description) {
        if (!condition) throw new AssertionError("Тест не пройден: " + description);
        passed++;
        System.out.println("[OK] " + description);
    }
}
