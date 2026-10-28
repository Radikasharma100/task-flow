package com.taskflow.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration
class ClockConfig {
    /** Injected wherever "now/today" matters so that time-dependent logic is testable. */
    @Bean
    fun clock(): Clock = Clock.systemDefaultZone()
}
