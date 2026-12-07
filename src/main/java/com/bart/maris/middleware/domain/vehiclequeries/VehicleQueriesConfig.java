package com.bart.maris.middleware.domain.vehiclequeries;

import com.bart.maris.middleware.domain.common.EglTexts;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.middleware.legacy.control.MessageResolver;
import com.bart.maris.middleware.legacy.layout.LegacyCatalog;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class VehicleQueriesConfig {
    @Bean
    VehicleQueriesBatchReportService vehicleQueriesBatchReportService(LegacyProgramService legacy, MessageResolver messages, LegacyCatalog catalog,
                                                                       Clock clock) {
        return new VehicleQueriesBatchReportService(legacy, messages, catalog, new EglTexts(), clock);
    }

    @Bean
    VehicleQueriesCarStatusService vehicleQueriesCarStatusService(LegacyProgramService legacy, MessageResolver messages, Clock clock) {
        return new VehicleQueriesCarStatusService(legacy, messages, new EglTexts(), clock);
    }

    @Bean
    VehicleQueriesHomeYardFleetService vehicleQueriesHomeYardFleetService(LegacyProgramService legacy, MessageResolver messages) {
        return new VehicleQueriesHomeYardFleetService(legacy, messages, new EglTexts());
    }

    @Bean
    VehicleQueriesCarHoursService vehicleQueriesCarHoursService(LegacyProgramService legacy, MessageResolver messages, Clock clock) {
        return new VehicleQueriesCarHoursService(legacy, messages, new EglTexts(), clock);
    }

    @Bean
    VehicleQueriesFleetReportService vehicleQueriesFleetReportService(LegacyProgramService legacy, MessageResolver messages) {
        return new VehicleQueriesFleetReportService(legacy, messages, new EglTexts());
    }

    @Bean
    VehicleQueriesRepeaterCarsService vehicleQueriesRepeaterCarsService(LegacyProgramService legacy, MessageResolver messages, LegacyCatalog catalog) {
        return new VehicleQueriesRepeaterCarsService(legacy, messages, catalog, new EglTexts());
    }

    @Bean
    VehicleQueriesHomeYardStatusService vehicleQueriesHomeYardStatusService(LegacyProgramService legacy, MessageResolver messages) {
        return new VehicleQueriesHomeYardStatusService(legacy, messages, new EglTexts());
    }

    @Bean
    VehicleQueriesYardStatusService vehicleQueriesYardStatusService(LegacyProgramService legacy, MessageResolver messages) {
        return new VehicleQueriesYardStatusService(legacy, messages, new EglTexts());
    }

    @Bean
    VehicleQueriesVehicleStatusService vehicleQueriesVehicleStatusService(LegacyProgramService legacy, MessageResolver messages, Clock clock) {
        return new VehicleQueriesVehicleStatusService(legacy, messages, new EglTexts(), clock);
    }

    @Bean
    VehicleQueriesCarInquiryService vehicleQueriesCarInquiryService(LegacyProgramService legacy, MessageResolver messages) {
        return new VehicleQueriesCarInquiryService(legacy, messages, new EglTexts());
    }
}
