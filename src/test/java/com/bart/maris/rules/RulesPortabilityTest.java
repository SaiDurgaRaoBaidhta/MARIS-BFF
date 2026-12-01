package com.bart.maris.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The business rules must stay movable into the backend (phase 2): code under com.bart.maris.rules may use only the
 * JDK and com.bart.maris.rules itself. No Spring, no middleware classes, no screen engine or EGL bundle.
 */
class RulesPortabilityTest {
    @Test
    void rulesUseOnlyTheJdkAndThemselves() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/bart/maris/rules"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                for (String line : Files.readAllLines(f)) {
                    String l = line.strip();
                    if (!l.startsWith("import ")) continue;
                    String what = l.replaceFirst("^import\\s+(static\\s+)?", "");
                    if (!what.startsWith("java.") && !what.startsWith("com.bart.maris.rules.")) bad.add(f.getFileName() + ": " + l);
                }
                String src = Files.readString(f);
                if (src.contains("com.bart.maris.middleware") || src.contains("org.springframework")) bad.add(f.getFileName() + ": names a middleware or Spring class");
            }
        }
        assertThat(bad).isEmpty();
    }
}
