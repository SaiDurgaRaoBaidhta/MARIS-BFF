package com.bart.maris.middleware.domain.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.bart.maris.middleware.support.Parity;
import org.junit.jupiter.api.Test;

/** Every constant of EglTextsData equals what the old screen bundle gives (computed with the code the services used before). */
class EglTextsDataTest {
    @Test
    void everyConstantEqualsTheOldScreens() {
        assertThat(EglTextsData.DATA).isNotEmpty();
        assertThat(ScreenDataSource.mismatches(Parity.bundle(), EglTextsData.DATA)).as("key -> value in the bundle").isEmpty();
    }
}
