package com.bart.maris.middleware.domain.consist;

import com.bart.maris.middleware.config.MarisProperties;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The consist maintenance screens' beans (make train, combine, clear, change, swap, split, move a car). */
@Configuration(proxyBeanMethods = false)
public class ConsistMaintenanceConfig {
    @Bean
    ConsistMaintenanceService consistMaintenanceService(MessageResolver messages, LegacyProgramService legacy, Clock clock,
                                                        MarisProperties props) {
        return new ConsistMaintenanceService(messages, legacy, clock, props.engine().terminalId());
    }

    @Bean
    ConsistCarLocationService consistCarLocationService(LegacyProgramService legacy) {
        return new ConsistCarLocationService(legacy);
    }
}
