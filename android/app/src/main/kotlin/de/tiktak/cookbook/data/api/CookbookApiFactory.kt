package de.tiktak.cookbook.data.api

import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Builds API clients for a server URL and API key. */
object CookbookApiFactory {

    const val API_KEY_HEADER = "X-Api-Key"
    const val ACCEPT_LANGUAGE_HEADER = "Accept-Language"
    private const val TIMEOUT_SECONDS = 20L
    private val JSON_MEDIA_TYPE = "application/json".toMediaType()

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun create(serverUrl: String, apiKey: String): CookbookApi {
        val client = OkHttpClient.Builder()
            .addInterceptor(apiKeyInterceptor(apiKey))
            .addInterceptor(acceptLanguageInterceptor())
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(normalizeBaseUrl(serverUrl))
            .client(client)
            .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE))
            .build()
            .create(CookbookApi::class.java)
    }

    /** Retrofit requires a base URL that ends with a slash. */
    fun normalizeBaseUrl(serverUrl: String): String {
        val trimmed = serverUrl.trim()
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    private fun apiKeyInterceptor(apiKey: String) = Interceptor { chain ->
        chain.proceed(chain.request().newBuilder().header(API_KEY_HEADER, apiKey).build())
    }

    /** The server formats quantities in step texts for this language; read per request to follow locale changes. */
    private fun acceptLanguageInterceptor() = Interceptor { chain ->
        val language = Locale.getDefault().toLanguageTag()
        chain.proceed(chain.request().newBuilder().header(ACCEPT_LANGUAGE_HEADER, language).build())
    }
}
