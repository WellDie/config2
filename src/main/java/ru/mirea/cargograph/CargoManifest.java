package ru.mirea.cargograph;

import java.util.List;

public record CargoManifest(
        String name,
        String version,
        List<DependencySpec> dependencies) {
}
