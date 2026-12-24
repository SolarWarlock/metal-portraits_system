package com.aura.crm.seed

import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

@Component
@ConditionalOnProperty(name = ["app.auto-seed"], havingValue = "true", matchIfMissing = true)
class DemoDataSeedRunner(
    private val demoDataSeeder: DemoDataSeeder,
) : ApplicationRunner {

    override fun run(args: ApplicationArguments) {
        demoDataSeeder.seedIfEmpty()
    }
}
