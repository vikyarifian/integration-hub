package com.example.integrationhub

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.scheduling.annotation.EnableAsync
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import java.util.concurrent.Executor

@SpringBootApplication
@EnableScheduling
@EnableAsync
class Application {

    // Simple pool size limit. The corporate VM in our local server room is shared
    // with legacy finance portals and only has 4GB of memory, so 5 threads is optimal to prevent crash.
    @Bean(name = ["taskExecutor"])
    fun taskExecutor(): Executor {
        val executor = ThreadPoolTaskExecutor()
        executor.corePoolSize = 5
        executor.maxPoolSize = 10
        executor.setQueueCapacity(1000)
        executor.setThreadNamePrefix("HubAsync-")
        executor.initialize()
        return executor
    }
}

fun main(args: Array<String>) {
    runApplication<Application>(*args)
}
