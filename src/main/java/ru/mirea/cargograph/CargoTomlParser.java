package ru.mirea.cargograph;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CargoTomlParser {
    private static final int MIN_KEY_INDEX = 1;
    private static final int MIN_QUOTED_VALUE_LENGTH = 2;

    public CargoManifest parse(String text, String expectedName) {
        ManifestState state = new ManifestState();
        String section = "";
        for (String raw : text.split("\\R")) {
            String line = stripComment(raw).trim();
            if (line.isEmpty()) continue;
            if (isSection(line)) {
                section = line.substring(1, line.length() - 1).trim();
                continue;
            }
            String[] pair = splitAssignment(line);
            if (pair != null) processAssignment(state, section, pair[0], pair[1]);
        }
        addDependencies(state);
        validatePackageName(state.packageName, expectedName);
        return new CargoManifest(state.packageName, state.packageVersion, state.dependencies);
    }

    private static final class ManifestState {
        private String packageName = "";
        private String packageVersion = "0.0.0";
        private final Map<String, String> workspace = new LinkedHashMap<>();
        private final Map<String, Map<String, String>> tables = new LinkedHashMap<>();
        private final List<DependencySpec> dependencies = new ArrayList<>();
    }

    private static void processAssignment(ManifestState state, String section,
                                          String key, String value) {
        if (section.equals("package")) {
            state.packageName = readString(key, value, "name", state.packageName);
            state.packageVersion = readString(key, value, "version", state.packageVersion);
        } else if (section.equals("workspace.dependencies")) {
            state.workspace.put(key, value);
        } else if (isDependencySection(section)) {
            state.tables.computeIfAbsent(section, ignored -> new LinkedHashMap<>()).put(key, value);
        }
    }

    private static void addDependencies(ManifestState state) {
        for (Map.Entry<String, Map<String, String>> table : state.tables.entrySet()) {
            String section = table.getKey();
            String kind = dependencyKind(section);
            int separator = section.indexOf("dependencies.") + "dependencies".length();
            if (section.contains("dependencies.")) {
                String alias = section.substring(separator + 1).replace("\"", "");
                state.dependencies.add(createDependency(alias, table.getValue(), state.workspace, kind));
            } else {
                addInlineDependencies(state, table.getValue(), kind);
            }
        }
    }

    private static void addInlineDependencies(ManifestState state, Map<String, String> entries, String kind) {
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            state.dependencies.add(createDependency(entry.getKey(), parseFields(entry.getValue()),
                    state.workspace, kind));
        }
    }

    private static boolean isSection(String line) {
        return line.startsWith("[") && line.endsWith("]");
    }

    private static boolean isDependencySection(String section) {
        return section.matches("(?:target\\..+\\.)?(?:(?:build|dev)-)?dependencies(?:\\..+)?");
    }

    private static String dependencyKind(String section) {
        String table = section.replaceFirst("^target\\..+?\\.(?=(?:(?:build|dev)-)?dependencies)", "");
        if (table.startsWith("build-")) return "build";
        if (table.startsWith("dev-")) return "dev";
        return "normal";
    }

    private static String[] splitAssignment(String line) {
        int index = line.indexOf('=');
        if (index < MIN_KEY_INDEX) return null;
        String key = line.substring(0, index).trim().replace("\"", "");
        return new String[]{key, line.substring(index + 1).trim()};
    }

    private static String readString(String key, String value,
                                     String target, String current) {
        if (!key.equals(target)) return current;
        return unquote(value);
    }

    private static DependencySpec createDependency(String alias, Map<String, String> fields,
                                                    Map<String, String> workspace, String kind) {
        Map<String, String> effective = new LinkedHashMap<>();
        if (Boolean.parseBoolean(fields.getOrDefault("workspace", "false"))) {
            effective.putAll(parseFields(workspace.getOrDefault(alias, "")));
        }
        effective.putAll(fields);
        boolean optional = Boolean.parseBoolean(effective.getOrDefault("optional", "false"));
        String actualName = unquote(effective.getOrDefault("package", alias));
        String requirement = unquote(effective.getOrDefault("version", "*"));
        if (effective.containsKey("git")) requirement = "@git:" + unquote(effective.get("git"));
        if (effective.containsKey("path")) requirement = "@path:" + unquote(effective.get("path"));
        return new DependencySpec(actualName, requirement, optional, kind);
    }

    private static Map<String, String> parseFields(String value) {
        Map<String, String> fields = new LinkedHashMap<>();
        String body = value.trim();
        if (body.startsWith("{") && body.endsWith("}")) {
            body = body.substring(1, body.length() - 1);
        } else if (body.startsWith("\"") || body.startsWith("'")) {
            fields.put("version", body);
            return fields;
        }
        for (String item : splitTopLevel(body, ',')) {
            String[] pair = splitAssignment(item.trim());
            if (pair != null) fields.put(pair[0], pair[1]);
        }
        return fields;
    }

    private static List<String> splitTopLevel(String value, char delimiter) {
        List<String> parts = new ArrayList<>();
        boolean quoted = false;
        char quote = '\0';
        int start = 0;
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if ((current == '"' || current == '\'') && !isEscaped(value, i)) {
                if (!quoted) { quoted = true; quote = current; }
                else if (quote == current) quoted = false;
            }
            if (current == delimiter && !quoted) {
                parts.add(value.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(value.substring(start));
        return parts;
    }

    private static boolean isEscaped(String value, int index) {
        return index > 0 && value.charAt(index - 1) == '\\';
    }

    private static String stripComment(String line) {
        boolean quoted = false;
        char quote = '\0';
        for (int i = 0; i < line.length(); i++) {
            char current = line.charAt(i);
            if ((current == '"' || current == '\'') && !isEscaped(line, i)) {
                if (!quoted) { quoted = true; quote = current; }
                else if (quote == current) quoted = false;
            }
            if (current == '#' && !quoted) return line.substring(0, i);
        }
        return line;
    }

    private static String unquote(String value) {
        String result = value.trim();
        if (result.length() >= MIN_QUOTED_VALUE_LENGTH && ((result.startsWith("\"")
                && result.endsWith("\"")) || (result.startsWith("'")
                && result.endsWith("'")))) {
            return result.substring(1, result.length() - 1);
        }
        return result;
    }

    private static void validatePackageName(String actual, String expected) {
        if (actual.isBlank()) throw new IllegalArgumentException(
                "В Cargo.toml не найден раздел [package] с параметром name.");
        if (!actual.equalsIgnoreCase(expected)) throw new IllegalArgumentException(
                "Имя пакета в Cargo.toml ('" + actual + "') не совпадает с --package ('"
                        + expected + "'). Укажите имя корневого Cargo-пакета.");
    }
}
