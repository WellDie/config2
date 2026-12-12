package ru.mirea.cargograph;

import java.util.List;

public record PackageVersion(
        String name,
        String version,
        List<DependencySpec> dependencies) {
    public String id() {
        return name + "@" + version;
    }
}
