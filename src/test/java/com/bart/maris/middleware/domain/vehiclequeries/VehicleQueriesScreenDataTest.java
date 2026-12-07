package com.bart.maris.middleware.domain.vehiclequeries;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.ScreenDataSource;
import com.bart.maris.middleware.support.Parity;
import org.junit.jupiter.api.Test;

/** Every constant of VehicleQueriesScreenData equals what the old screen bundle gives (computed with the code the services used before). */
class VehicleQueriesScreenDataTest {
    @Test
    void everyConstantEqualsTheOldScreens() {
        assertThat(VehicleQueriesScreenData.DATA).isNotEmpty();
        assertThat(ScreenDataSource.mismatches(Parity.bundle(), VehicleQueriesScreenData.DATA)).as("key -> value in the bundle").isEmpty();
    }
}
