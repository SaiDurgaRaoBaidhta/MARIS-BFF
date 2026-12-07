package com.bart.maris.middleware.domain.incidentevents;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.domain.common.ScreenDataSource;
import com.bart.maris.middleware.support.Parity;
import org.junit.jupiter.api.Test;

/** Every constant of IncidentEventsScreenData equals what the old screen bundle gives (computed with the code the services used before). */
class IncidentEventsScreenDataTest {
    @Test
    void everyConstantEqualsTheOldScreens() {
        assertThat(IncidentEventsScreenData.DATA).isNotEmpty();
        assertThat(ScreenDataSource.mismatches(Parity.bundle(), IncidentEventsScreenData.DATA)).as("key -> value in the bundle").isEmpty();
    }
}
