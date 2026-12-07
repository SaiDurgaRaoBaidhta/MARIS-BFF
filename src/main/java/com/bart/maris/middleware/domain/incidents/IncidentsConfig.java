package com.bart.maris.middleware.domain.incidents;

import com.bart.maris.middleware.config.MarisProperties;
import com.bart.maris.middleware.domain.common.EglTexts;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The incidents module's beans; updates are recorded with the terminal id the screens use. */
@Configuration(proxyBeanMethods = false)
public class IncidentsConfig {
    @Bean
    IncidentScreens incidentScreens() {
        return new IncidentScreens();
    }

    @Bean
    IncidentsTrainService incidentsTrainService(LegacyProgramService legacy, MessageResolver messages, IncidentScreens incidentScreens,
                                                Clock clock, MarisProperties props) {
        return new IncidentsTrainService(legacy, messages, new EglTexts(), incidentScreens, clock, props.engine().terminalId());
    }

    @Bean
    IncidentsRevenueService incidentsRevenueService(LegacyProgramService legacy, MessageResolver messages, IncidentScreens incidentScreens,
                                                    IncidentsTrainService train, Clock clock, MarisProperties props) {
        return new IncidentsRevenueService(legacy, messages, new EglTexts(), incidentScreens, train, clock, props.engine().terminalId());
    }

    @Bean
    IncidentsCarService incidentsCarService(LegacyProgramService legacy, MessageResolver messages, IncidentScreens incidentScreens,
                                            Clock clock, MarisProperties props) {
        return new IncidentsCarService(legacy, messages, new EglTexts(), incidentScreens, clock, props.engine().terminalId());
    }
}
