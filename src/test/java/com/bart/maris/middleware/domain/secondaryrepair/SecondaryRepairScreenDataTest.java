package com.bart.maris.middleware.domain.secondaryrepair;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.ScreenDataSource;
import com.bart.maris.middleware.support.Parity;
import org.junit.jupiter.api.Test;

/** Every constant of SecondaryRepairScreenData equals what the old screen bundle gives (computed with the code the services used before). */
class SecondaryRepairScreenDataTest {
    @Test
    void everyConstantEqualsTheOldScreens() {
        assertThat(SecondaryRepairScreenData.DATA).isNotEmpty();
        assertThat(ScreenDataSource.mismatches(Parity.bundle(), SecondaryRepairScreenData.DATA)).as("key -> value in the bundle").isEmpty();
    }
}
