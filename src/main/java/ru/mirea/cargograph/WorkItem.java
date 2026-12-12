package ru.mirea.cargograph;

import java.util.List;

public record WorkItem(
        String name,
        String version,
        String id,
        List<DependencySpec> dependencies) {
}
