package com.aura.crm

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class AuraApplication

@Suppress("SpreadOperator")
fun main(args: Array<String>) {
    runApplication<AuraApplication>(*args)
}
