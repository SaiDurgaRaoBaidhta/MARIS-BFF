package com.bart.maris.middleware.domain.vehiclemaint;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.ScreenDataSource;
import com.bart.maris.middleware.support.Parity;
import org.junit.jupiter.api.Test;

/** Every constant of VehicleMaintScreenData equals what the old screen bundle gives (computed with the code the services used before). */
class VehicleMaintScreenDataTest {
    @Test
    void everyConstantEqualsTheOldScreens() {
        assertThat(VehicleMaintScreenData.DATA).isNotEmpty();
        assertThat(ScreenDataSource.mismatches(Parity.bundle(), VehicleMaintScreenData.DATA)).as("key -> value in the bundle").isEmpty();
    }
}
