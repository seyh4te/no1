package com.example.data.repository

import com.example.data.local.PreferencesDataStore
import com.example.domain.model.ExchangeRateQuote
import com.example.domain.model.ExchangeRateSource
import com.example.utils.CurrencyConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class RemoteExchangeRate(
    val khrPerUsd: Double,
    val providerName: String,
    val fetchedAtMillis: Long
)

fun interface ExchangeRateClient {
    suspend fun fetchUsdToKhr(): Result<RemoteExchangeRate>
}

class HttpExchangeRateClient : ExchangeRateClient {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetchUsdToKhr(): Result<RemoteExchangeRate> = withContext(Dispatchers.IO) {
        val primary = runCatching { fetchOpenErApi() }
        if (primary.isSuccess) return@withContext primary

        val fallback = runCatching { fetchJsDelivrCurrencyApi() }
        if (fallback.isSuccess) return@withContext fallback

        Result.failure(
            fallback.exceptionOrNull()
                ?: primary.exceptionOrNull()
                ?: IllegalStateException("Unable to fetch live USD/KHR exchange rate")
        )
    }

    private fun fetchOpenErApi(): RemoteExchangeRate {
        val body = httpGetLimited("https://open.er-api.com/v6/latest/USD")
        val root = json.parseToJsonElement(body).jsonObject
        val status = root["result"]?.jsonPrimitive?.content
        require(status == null || status.equals("success", ignoreCase = true)) {
            "Exchange rate provider returned unsuccessful status"
        }
        val rates = root["rates"]?.jsonObject
            ?: error("Missing rates object in exchange rate response")
        val khrRate = rates["KHR"]?.jsonPrimitive?.doubleOrNull
            ?: error("KHR rate missing from response")
        validateRemoteRate(khrRate)
        val updatedUnix = root["time_last_update_unix"]?.jsonPrimitive?.longOrNull
        val timestampMillis = if (updatedUnix != null && updatedUnix > 0L) {
            updatedUnix * 1000L
        } else {
            System.currentTimeMillis()
        }
        return RemoteExchangeRate(
            khrPerUsd = khrRate,
            providerName = PROVIDER_OPEN_ER,
            fetchedAtMillis = timestampMillis
        )
    }

    private fun fetchJsDelivrCurrencyApi(): RemoteExchangeRate {
        val body = httpGetLimited(
            "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json"
        )
        val root = json.parseToJsonElement(body).jsonObject
        val usdRates = root["usd"]?.jsonObject
            ?: error("Missing usd object in fallback exchange rate response")
        val khrRate = usdRates["khr"]?.jsonPrimitive?.doubleOrNull
            ?: error("KHR rate missing from fallback response")
        validateRemoteRate(khrRate)
        return RemoteExchangeRate(
            khrPerUsd = khrRate,
            providerName = PROVIDER_CURRENCY_API,
            fetchedAtMillis = System.currentTimeMillis()
        )
    }

    private fun validateRemoteRate(rate: Double) {
        require(rate.isFinite() && rate in MIN_PLAUSIBLE_KHR_PER_USD..MAX_PLAUSIBLE_KHR_PER_USD) {
            "Exchange rate outside plausible USD/KHR bounds"
        }
    }

    private fun httpGetLimited(urlString: String): String {
        val url = URL(urlString)
        require(url.protocol.equals("https", ignoreCase = true)) {
            "Only HTTPS exchange rate endpoints are allowed"
        }
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            useCaches = false
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            require(code in 200..299) { "HTTP $code from exchange rate server" }
            val input = conn.inputStream ?: error("Empty response body")
            return input.use { stream ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                var total = 0L
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    total += read
                    require(total <= MAX_RESPONSE_BYTES) {
                        "Exchange rate response exceeded safe size limit"
                    }
                    out.write(buffer, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val PROVIDER_OPEN_ER = "open.er-api.com"
        const val PROVIDER_CURRENCY_API = "currency-api"
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val READ_TIMEOUT_MS = 5_000
        private const val MAX_RESPONSE_BYTES = 128L * 1024L
        const val MIN_PLAUSIBLE_KHR_PER_USD = 100.0
        const val MAX_PLAUSIBLE_KHR_PER_USD = 100_000.0
    }
}

open class ExchangeRateRepository(
    private val preferencesDataStore: PreferencesDataStore,
    private val client: ExchangeRateClient = HttpExchangeRateClient(),
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    open fun isQuoteStale(fetchedAtMillis: Long): Boolean {
        if (fetchedAtMillis <= 0L) return true
        return (clockMillis() - fetchedAtMillis) >= STALE_AFTER_MILLIS
    }

    open suspend fun refreshLiveRate(): Result<ExchangeRateQuote> {
        val remoteResult = client.fetchUsdToKhr()
        return remoteResult.mapCatching { remote ->
            require(
                CurrencyConverter.isValidRate(remote.khrPerUsd) &&
                    remote.khrPerUsd in HttpExchangeRateClient.MIN_PLAUSIBLE_KHR_PER_USD..HttpExchangeRateClient.MAX_PLAUSIBLE_KHR_PER_USD
            ) {
                "Invalid USD/KHR rate received"
            }
            val now = clockMillis()
            preferencesDataStore.saveLiveExchangeRate(
                khrPerUsd = remote.khrPerUsd,
                updatedAtMillis = remote.fetchedAtMillis.takeIf { it > 0L } ?: now,
                sourceName = remote.providerName
            )
            ExchangeRateQuote(
                khrPerUsd = remote.khrPerUsd,
                source = ExchangeRateSource.LIVE_API,
                providerName = remote.providerName,
                fetchedAtMillis = remote.fetchedAtMillis.takeIf { it > 0L } ?: now,
                isStale = false
            )
        }
    }

    open fun buildQuoteFromPreferences(
        khrPerUsdRate: Double,
        updatedAtMillis: Long,
        storedSource: String
    ): ExchangeRateQuote {
        val normalizedRate = CurrencyConverter.normalizeRate(khrPerUsdRate)
        val source = when {
            storedSource == "MANUAL" -> ExchangeRateSource.MANUAL
            updatedAtMillis <= 0L || storedSource == "DEFAULT" -> ExchangeRateSource.DEFAULT
            else -> ExchangeRateSource.CACHED
        }
        val provider = when (source) {
            ExchangeRateSource.MANUAL, ExchangeRateSource.DEFAULT -> ""
            ExchangeRateSource.CACHED, ExchangeRateSource.LIVE_API -> storedSource
        }
        return ExchangeRateQuote(
            khrPerUsd = normalizedRate,
            source = source,
            providerName = provider,
            fetchedAtMillis = updatedAtMillis,
            isStale = source != ExchangeRateSource.MANUAL && isQuoteStale(updatedAtMillis)
        )
    }

    companion object {
        const val STALE_AFTER_MILLIS = 60L * 60L * 1000L // 1 hour
    }
}
