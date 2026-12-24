package com.aura.crm.config

import org.springframework.boot.SpringApplication
import org.springframework.boot.env.EnvironmentPostProcessor
import org.springframework.core.env.ConfigurableEnvironment
import org.springframework.core.env.MapPropertySource
import org.springframework.core.env.StandardEnvironment
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class DatabaseUrlEnvironmentPostProcessor : EnvironmentPostProcessor {

    override fun postProcessEnvironment(
        environment: ConfigurableEnvironment,
        application: SpringApplication,
    ) {
        if (hasExplicitDatasourceUrl(environment)) {
            return
        }

        val rawUrl = environment.getProperty(DATABASE_URL_KEY)?.trim()
        if (rawUrl.isNullOrEmpty()) {
            return
        }

        val parsed = parseDatabaseUrl(rawUrl) ?: return
        val propertySource = MapPropertySource(PROPERTY_SOURCE_NAME, parsed)
        val sources = environment.propertySources
        if (sources.contains(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME)) {
            sources.addAfter(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, propertySource)
        } else {
            sources.addFirst(propertySource)
        }
    }

    private fun hasExplicitDatasourceUrl(environment: ConfigurableEnvironment): Boolean {
        val explicitSources = listOf(
            "commandLineArgs",
            StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME,
            StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
        )
        return explicitSources.any { sourceName ->
            val source = environment.propertySources.get(sourceName)
            val direct = source?.getProperty("spring.datasource.url") as? String
            val envStyle = source?.getProperty("SPRING_DATASOURCE_URL") as? String
            (direct?.isNotBlank() == true) || (envStyle?.isNotBlank() == true)
        }
    }

    companion object {
        private const val DATABASE_URL_KEY = "DATABASE_URL"
        private const val PROPERTY_SOURCE_NAME = "databaseUrlProperties"
        private const val DEFAULT_PG_PORT = 5432

        fun parseDatabaseUrl(rawUrl: String): Map<String, Any>? {
            if (rawUrl.startsWith("jdbc:")) {
                return mapOf("spring.datasource.url" to rawUrl)
            }
            if (!rawUrl.startsWith("postgresql://") && !rawUrl.startsWith("postgres://")) {
                return null
            }

            val uri = URI(rawUrl)
            val host = uri.host ?: return null
            val port = if (uri.port > 0) uri.port else DEFAULT_PG_PORT
            val database = uri.path?.trimStart('/').orEmpty()
            val querySuffix = uri.rawQuery?.takeIf { it.isNotBlank() }?.let { "?$it" }.orEmpty()
            val jdbcUrl = "jdbc:postgresql://$host:$port/$database$querySuffix"

            val props = mutableMapOf<String, Any>("spring.datasource.url" to jdbcUrl)
            extractCredentials(uri.rawUserInfo, props)
            return props
        }

        private fun extractCredentials(rawUserInfo: String?, props: MutableMap<String, Any>) {
            if (rawUserInfo.isNullOrBlank()) {
                return
            }
            val colonIndex = rawUserInfo.indexOf(':')
            if (colonIndex >= 0) {
                val username = decode(rawUserInfo.substring(0, colonIndex))
                val password = decode(rawUserInfo.substring(colonIndex + 1))
                props["spring.datasource.username"] = username
                props["spring.datasource.password"] = password
            } else {
                props["spring.datasource.username"] = decode(rawUserInfo)
            }
        }

        private fun decode(value: String): String =
            URLDecoder.decode(value, StandardCharsets.UTF_8)
    }
}
