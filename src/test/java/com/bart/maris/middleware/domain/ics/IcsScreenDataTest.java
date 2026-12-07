package com.bart.maris.middleware.domain.ics;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.ScreenDataSource;
import com.bart.maris.middleware.support.Parity;
import org.junit.jupiter.api.Test;

/** Every constant of IcsScreenData equals what the old screen bundle gives (computed with the code the services used before). */
class IcsScreenDataTest {
    @Test
    void everyConstantEqualsTheOldScreens() {
        assertThat(IcsScreenData.DATA).isNotEmpty();
        assertThat(ScreenDataSource.mismatches(Parity.bundle(), IcsScreenData.DATA)).as("key -> value in the bundle").isEmpty();
    }
}
