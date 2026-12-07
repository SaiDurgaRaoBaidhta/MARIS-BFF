package com.bart.maris.middleware.domain.configqueries;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.ScreenDataSource;
import com.bart.maris.middleware.support.Parity;
import org.junit.jupiter.api.Test;

/** Every constant of ConfigQueriesScreenData equals what the old screen bundle gives (computed with the code the services used before). */
class ConfigQueriesScreenDataTest {
    @Test
    void everyConstantEqualsTheOldScreens() {
        assertThat(ConfigQueriesScreenData.DATA).isNotEmpty();
        assertThat(ScreenDataSource.mismatches(Parity.bundle(), ConfigQueriesScreenData.DATA)).as("key -> value in the bundle").isEmpty();
    }
}
