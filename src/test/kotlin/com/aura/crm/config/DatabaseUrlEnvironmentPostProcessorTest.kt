package com.aura.crm.config

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.SpringApplication
import org.springframework.core.env.MapPropertySource
import org.springframework.core.env.StandardEnvironment

class DatabaseUrlEnvironmentPostProcessorTest {

    private val processor = DatabaseUrlEnvironmentPostProcessor()

    @Test
    fun `parses postgresql URI with credentials and port`() {
        val parsed = DatabaseUrlEnvironmentPostProcessor.parseDatabaseUrl(
            "postgresql://crm:secret123@db.internal:5433/aura_crm",
        )

        assertThat(parsed).containsEntry("spring.datasource.url", "jdbc:postgresql://db.internal:5433/aura_crm")
        assertThat(parsed).containsEntry("spring.datasource.username", "crm")
        assertThat(parsed).containsEntry("spring.datasource.password", "secret123")
    }

    @Test
    fun `parses postgres URI with default port, query params, and URL-encoded password`() {
        val parsed = DatabaseUrlEnvironmentPostProcessor.parseDatabaseUrl(
            "postgres://admin:p%40ss%3Aword@pg.example.com/crm?sslmode=require",
        )

        assertThat(parsed)
            .containsEntry("spring.datasource.url", "jdbc:postgresql://pg.example.com:5432/crm?sslmode=require")
        assertThat(parsed).containsEntry("spring.datasource.username", "admin")
        assertThat(parsed).containsEntry("spring.datasource.password", "p@ss:word")
    }

    @Test
    fun `passes through jdbc URL untouched`() {
        val parsed = DatabaseUrlEnvironmentPostProcessor.parseDatabaseUrl(
            "jdbc:postgresql://localhost:5432/crm",
        )

        assertThat(parsed).containsExactlyEntriesOf(
            mapOf("spring.datasource.url" to "jdbc:postgresql://localhost:5432/crm"),
        )
    }

    @Test
    fun `applies DATABASE_URL when spring datasource url is not explicitly set`() {
        val env = StandardEnvironment()
        env.propertySources.addFirst(
            MapPropertySource("testEnv", mapOf("DATABASE_URL" to "postgresql://u:p@db:5432/crm")),
        )

        processor.postProcessEnvironment(env, SpringApplication())

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://db:5432/crm")
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("u")
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("p")
    }

    @Test
    fun `does not override explicit system property spring datasource url`() {
        val env = StandardEnvironment()
        env.propertySources.addFirst(
            MapPropertySource("testEnv", mapOf("DATABASE_URL" to "postgresql://u:p@db:5432/crm")),
        )
        env.propertySources.replace(
            StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME,
            MapPropertySource(
                StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME,
                mapOf("spring.datasource.url" to "jdbc:postgresql://override:5432/test"),
            ),
        )

        processor.postProcessEnvironment(env, SpringApplication())

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://override:5432/test")
    }
}
