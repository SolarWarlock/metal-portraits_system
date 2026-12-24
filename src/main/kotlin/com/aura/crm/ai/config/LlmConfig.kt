package com.aura.crm.ai.config

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.http.HttpClient
import java.time.Duration

@Configuration
@EnableConfigurationProperties(LlmProperties::class)
class LlmConfig {

    @Bean
    fun llmRestClient(
        restClientBuilder: RestClient.Builder,
        properties: LlmProperties,
    ): RestClient {
        val timeout = Duration.ofSeconds(properties.timeoutSeconds.coerceAtLeast(1L))
        val httpClient = HttpClient.newBuilder()
            .connectTimeout(timeout)
            .build()
        val requestFactory = JdkClientHttpRequestFactory(httpClient).apply {
            setReadTimeout(timeout)
        }
        return restClientBuilder
            .requestFactory(requestFactory)
            .build()
    }
}
