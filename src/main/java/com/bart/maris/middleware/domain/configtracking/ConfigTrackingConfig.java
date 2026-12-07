package com.bart.maris.middleware.domain.configtracking;

import com.bart.maris.middleware.config.MarisProperties;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The configuration tracking module's beans (VHCF01I car configuration, VFCF05I its report printer window). */
@Configuration(proxyBeanMethods = false)
public class ConfigTrackingConfig {
    @Bean
    ConfigTrackingCarService configTrackingCarService(LegacyProgramService legacy, Clock clock, MarisProperties props) {
        return new ConfigTrackingCarService(legacy, clock, props.engine().terminalId());
    }

    @Bean
    ConfigTrackingReportService configTrackingReportService(LegacyProgramService legacy, MessageResolver messages) {
        return new ConfigTrackingReportService(legacy, messages);
    }
}
