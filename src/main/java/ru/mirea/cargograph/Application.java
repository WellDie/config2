package ru.mirea.cargograph;

import java.io.IOException;

public final class Application {
    public void run(Options options) throws IOException, InterruptedException {
        if (options.testMode()) {
            throw new IllegalArgumentException(
                    "Чтение тестового графа доступно начиная с этапа 3.");
        }
        String text = new CargoTomlFetcher().fetch(options.repository());
        CargoManifest manifest = new CargoTomlParser().parse(text, options.packageName());
        System.out.println("Прямые зависимости:");
        for (DependencySpec dependency : manifest.dependencies()) {
            String optional = dependency.optional() ? ", необязательная" : "";
            System.out.printf("  - %s (%s, %s%s)%n",
                    dependency.name(), dependency.versionRequirement(), dependency.kind(), optional);
        }
    }
}
