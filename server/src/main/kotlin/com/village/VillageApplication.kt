package com.village

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.boot.runApplication

@SpringBootApplication
@EnableScheduling
class VillageApplication

fun main(args: Array<String>) {
    runApplication<VillageApplication>(*args)
}
