package com.bart.maris.middleware.domain.incidents;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.ScreenDataSource;
import com.bart.maris.middleware.support.Parity;
import org.junit.jupiter.api.Test;

/** Every constant of IncidentsScreenData equals what the old screen bundle gives (computed with the code the services used before). */
class IncidentsScreenDataTest {
    @Test
    void everyConstantEqualsTheOldScreens() {
        assertThat(IncidentsScreenData.DATA).isNotEmpty();
        assertThat(ScreenDataSource.mismatches(Parity.bundle(), IncidentsScreenData.DATA)).as("key -> value in the bundle").isEmpty();
    }
}
