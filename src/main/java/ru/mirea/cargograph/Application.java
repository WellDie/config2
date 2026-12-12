package ru.mirea.cargograph;

import java.io.IOException;
import java.util.List;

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
        if (options.reverseMode()) {
            printReverseDependencies(graph, root);
            return;
        }
        DependencyGraph reachable = graph.reachableFrom(root);
        printCycleStatus(reachable);
        for (String node : reachable.nodes()) {
            System.out.println(node + " -> " + String.join(", ", reachable.dependenciesOf(node)));
        }
    }

    private void printReverseDependencies(DependencyGraph graph, String rootId) {
        List<String> reverse = graph.reverseDependencies(rootId);
        System.out.println("\nОбратные зависимости для " + rootId + ":");
        if (reverse.isEmpty()) System.out.println("  Нет зависимых пакетов.");
        for (String item : reverse) System.out.println("  - " + graph.labelOf(item));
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
