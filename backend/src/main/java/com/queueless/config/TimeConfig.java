package com.queueless.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * A queue belongs to a calendar day, and "today" depends on the time zone of
 * the place being served. Code asks this Clock for the date instead of calling
 * LocalDate.now() directly, so the zone is configured in one place and tests
 * can substitute a fixed clock.
 */
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock(@Value("${queueless.zone}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
