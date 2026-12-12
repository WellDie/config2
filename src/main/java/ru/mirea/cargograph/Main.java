package ru.mirea.cargograph;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        try {
            if (args.length == 1 && java.util.Set.of("--help", "-h").contains(args[0])) {
                printHelp();
                return;
            }
            Options options = Options.parse(args);
            new Application().run(options);
        } catch (IllegalArgumentException | java.io.IOException ex) {
            System.err.println("Ошибка: " + ex.getMessage());
            System.exit(2);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            System.err.println("Загрузка прервана.");
            System.exit(130);
        }
    }

    private static void printHelp() {
        System.out.println("Укажите пакет и HTTP(S)-адрес репозитория или Cargo.toml.");
        System.out.println("  run --package NAME --repository URL [--output graph.svg] [--reverse]");
        System.out.println("  run --package A --test --repo-file test-repo/graph.txt [--output graph.svg] [--reverse]");
    }
}
