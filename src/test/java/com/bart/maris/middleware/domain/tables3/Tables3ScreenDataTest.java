package com.bart.maris.middleware.domain.tables3;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.ScreenDataSource;
import com.bart.maris.middleware.support.Parity;
import org.junit.jupiter.api.Test;

/** Every constant of Tables3ScreenData equals what the old screen bundle gives (computed with the code the services used before). */
class Tables3ScreenDataTest {
    @Test
    void everyConstantEqualsTheOldScreens() {
        assertThat(Tables3ScreenData.DATA).isNotEmpty();
        assertThat(ScreenDataSource.mismatches(Parity.bundle(), Tables3ScreenData.DATA)).as("key -> value in the bundle").isEmpty();
    }
}
