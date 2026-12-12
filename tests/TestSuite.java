package ru.mirea.cargograph;

import java.nio.file.Path;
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
        testBreadthFirstReachability();
        testSemverRequirements();
        testCyclesAndReverseDependencies();
        testPlantUmlAndSvgExport();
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

    private void testBreadthFirstReachability() throws Exception {
        DependencyGraph graph = new TestRepositoryLoader().load(
                Path.of("test-repo", "graph.txt"));
        DependencyGraph reachable = graph.reachableFrom("A");
        check(reachable.nodes().equals(java.util.Set.of("A", "B", "C", "D", "E", "F")), "состав графа BFS");
        check(reachable.dependenciesOf("A").containsAll(List.of("B", "C")),
                "BFS сохраняет прямые рёбра");
        check(graph.reachableFrom("H").nodes().equals(java.util.Set.of("H")),
                "BFS сохраняет изолированный узел");
        check(reachable.hasCycle(), "обход сохраняет цикл C → D → C");
        check(!graph.reachableFrom("H").hasCycle(), "у изолированного H нет цикла");
    }

    private void testSemverRequirements() {
        check(Semver.matches("1.9.0", "^1.2"), "совпадение по ограничению ^");
        check(!Semver.matches("2.0.0", "^1.2"), "верхняя граница ^");
        check(Semver.matches("1.4.5", ">=1.0, <2.0"), "сочетание границ версии");
        check(!Semver.matches("1.5.0", "~1.4.0"), "верхняя граница ~");
    }

    private void testCyclesAndReverseDependencies() throws Exception {
        DependencyGraph graph = new TestRepositoryLoader().load(
                Path.of("test-repo", "graph.txt"));
        check(graph.hasCycle(), "обнаружение цикла");
        List<String> reverse = graph.reverseDependencies("D");
        check(reverse.equals(List.of("B", "C", "A", "F", "G", "I", "E", "J", "K")),
                "порядок обратного BFS от D");
        check(!reverse.contains("D"), "обратный обход исключает исходный пакет");
        check(graph.reverseDependencies("H").isEmpty(),
                "у изолированного пакета нет зависимых");
        check(graph.reverseDependencies("A").equals(List.of("G", "I", "J", "K")),
                "обратный BFS от A обходит несколько уровней");
    }

    private void testPlantUmlAndSvgExport() throws Exception {
        DependencyGraph graph = new TestRepositoryLoader().load(
                Path.of("test-repo", "graph.txt"));
        String plantUml = new PlantUmlExporter().render(graph, "A");
        String svg = new SvgExporter().render(graph, "A");
        check(plantUml.startsWith("@startuml") && plantUml.contains("@enduml"),
                "границы диаграммы PlantUML");
        check(plantUml.contains("node0 -->") || plantUml.contains(" --> "),
                "рёбра в PlantUML");
        check(svg.contains("<svg") && svg.contains("</svg>"), "формат SVG");
        check(svg.contains("&amp;") || svg.contains("<text"), "подписи узлов SVG");
    }

    private void check(boolean condition, String description) {
        if (!condition) throw new AssertionError("Тест не пройден: " + description);
        passed++;
        System.out.println("[OK] " + description);
    }
}
