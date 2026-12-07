package com.bart.maris.middleware.domain.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Part B: the main code of these modules must not read the old screen bundle or use the screen engine at run time. */
class ScreenDataMainCodeTest {
    private static final List<String> MODULES = List.of("common", "carbright", "carwash", "configqueries", "ics", "incidentevents", "incidents",
            "prevmaint", "repair", "secondaryrepair", "tables2", "tables3", "vehiclemaint", "vehiclequeries", "wayside");
    private static final Pattern FORBIDDEN = Pattern.compile("ScreenBundle|middleware\\.engine\\.|EglTexts\\(screens");

    @Test
    void noModuleMainCodeUsesTheScreenBundleOrEngine() throws IOException {
        List<String> hits = new ArrayList<>();
        for (String m : MODULES) {
            Path dir = Path.of("src/main/java/com/bart/maris/middleware/domain", m);
            try (Stream<Path> files = Files.list(dir)) {
                for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    if (FORBIDDEN.matcher(Files.readString(f)).find()) hits.add(f.toString());
                }
            }
        }
        assertThat(hits).isEmpty();
    }
}
