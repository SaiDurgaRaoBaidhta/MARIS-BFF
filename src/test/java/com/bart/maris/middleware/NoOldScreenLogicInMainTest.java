package com.bart.maris.middleware;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The guarantee: the shipped application runs only the new Java business logic and calls only the old backend
 * programs. The old screens' logic (the EGL screen engine, its interpreter and the screen bundle generated from the EGL
 * source) lives under src/test only, where the differential and live tests use it as the reference to compare against.
 * This test fails the build if any of it comes back into src/main or into the built classes.
 */
class NoOldScreenLogicInMainTest {
    private static final Path MAIN_JAVA = Path.of("src/main/java");
    private static final Path MAIN_RESOURCES = Path.of("src/main/resources");
    private static final Path MAIN_CLASSES = Path.of("target/classes");
    /** the engine package, its entry classes, the live-engine endpoint and the bundle location */
    private static final Pattern FORBIDDEN = Pattern.compile(
            "com\\.bart\\.maris\\.middleware\\.engine|\\bScreenBundle\\b|\\bScreenEngine\\b|\\bScreenSession\\b|\\bInterp\\b"
                    + "|LiveScreenController|\"/api/v1/ui\\b|egl-screens");

    @Test
    void mainJavaHasNoEngineOrBundle() throws IOException {
        List<String> hits = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN_JAVA)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                if (f.endsWith(Path.of("config/MarisProperties.java"))) continue; // only the test-run setting maris.engine.*
                List<String> lines = Files.readAllLines(f);
                for (int i = 0; i < lines.size(); i++) {
                    if (FORBIDDEN.matcher(lines.get(i)).find()) hits.add(f + ":" + (i + 1) + ": " + lines.get(i).strip());
                }
            }
        }
        assertThat(hits).as("old screen engine / bundle references in src/main/java").isEmpty();
    }

    @Test
    void noEnginePackageOrEglSourcesInMain() throws IOException {
        assertThat(MAIN_JAVA.resolve("com/bart/maris/middleware/engine")).doesNotExist();
        assertThat(MAIN_RESOURCES.resolve("egl-screens")).doesNotExist();
        try (Stream<Path> files = Files.walk(MAIN_RESOURCES)) {
            assertThat(files.filter(p -> p.toString().endsWith(".egl")).map(Path::toString).toList())
                    .as("EGL source files in src/main/resources").isEmpty();
        }
    }

    @Test
    void builtClassesHaveNoEngineOrBundle() throws IOException {
        if (!Files.isDirectory(MAIN_CLASSES)) return; // nothing built (the source checks above still ran)
        assertThat(MAIN_CLASSES.resolve("com/bart/maris/middleware/engine")).doesNotExist();
        assertThat(MAIN_CLASSES.resolve("egl-screens")).doesNotExist();
        assertThat(MAIN_CLASSES.resolve("com/bart/maris/middleware/api/ui/LiveScreenController.class")).doesNotExist();
        assertThat(MAIN_CLASSES.resolve("com/bart/maris/middleware/config/EngineConfig.class")).doesNotExist();
    }

    @Test
    void theOldScreenLogicStaysAvailableToTheTests() {
        // the reference the differential tests compare against is still there, under src/test
        assertThat(Path.of("src/test/java/com/bart/maris/middleware/engine/ScreenEngine.java")).exists();
        assertThat(Path.of("src/test/resources/egl-screens/screens.json")).exists();
    }
}
