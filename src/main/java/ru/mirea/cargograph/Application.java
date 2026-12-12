package ru.mirea.cargograph;

import java.io.IOException;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Application {
    public void run(Options options) throws IOException, InterruptedException {
        if (options.testMode()) {
            DependencyGraph graph = new TestRepositoryLoader().load(options.testRepository());
            processGraph(options, graph, options.packageName());
            return;
        }
        CargoDependencyService.BuildResult result = new CargoDependencyService()
                .build(options.packageName(), options.repository());
        printWarnings(result.warnings());
        processGraph(options, result.graph(), result.rootId());
    }

    private void processGraph(Options options, DependencyGraph graph, String root) throws IOException {
        DependencyGraph reachable = graph.reachableFrom(root);
        printCycleStatus(reachable);
        exportGraph(options, reachable, root);
    }

    private void exportGraph(Options options, DependencyGraph graph, String root)
            throws IOException {
        String plantUml = new PlantUmlExporter().render(graph, root);
        Path svgPath = options.outputFile();
        Path pumlPath = siblingWithExtension(svgPath, ".puml");
        writeFile(pumlPath, plantUml);
        writeFile(svgPath, new SvgExporter().render(graph, root));
        System.out.println("\nPlantUML-описание графа:");
        System.out.println(plantUml);
        System.out.println("SVG сохранен: " + svgPath.toAbsolutePath());
        System.out.println("PlantUML сохранен: " + pumlPath.toAbsolutePath());
    }

    private static Path siblingWithExtension(Path file, String extension) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot < 0 ? name : name.substring(0, dot);
        return file.resolveSibling(base + extension);
    }

    private static void writeFile(Path path, String content) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }

    private void printWarnings(List<String> warnings) {
        for (String warning : warnings) System.err.println("Предупреждение: " + warning);
    }

    private void printCycleStatus(DependencyGraph graph) {
        System.out.println("\nУзлов в графе: " + graph.size());
        System.out.println(graph.hasCycle()
                ? "Обнаружен цикл: обход не раскрывает узлы повторно."
                : "Циклические зависимости не обнаружены.");
    }
}
