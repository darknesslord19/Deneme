package com.nuvio.tv.core.network

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * DNS-over-HTTPS resolver with automatic fallback to the device's own DNS.
 *
 * Some networks/ISPs resolve or throttle scraper/streaming domains very slowly
 * (or not at all) through their default resolver, while the same domains
 * resolve instantly through a public DoH resolver. A cheap Android TV box
 * usually just uses the router/ISP DNS as-is, while a phone may have a
 * custom "Private DNS" configured — which is why the same app can feel much
 * slower on TV than on phone on the very same network.
 *
 * This tries the device's own (system) DNS first — the normal, fast path for
 * almost everyone — and only falls through to Cloudflare's then Google's DoH
 * endpoint if system DNS fails. Some networks block or heavily throttle
 * connections to 1.1.1.1/8.8.8.8 themselves, so trying DoH first made things
 * slower, not faster, on those networks. Trying system DNS first means DoH
 * only ever adds a resolver, never adds delay, for everyone else.
 */
class ResilientDohDns private constructor(
    private val resolvers: List<Dns>
) : Dns {

    override fun lookup(hostname: String): List<InetAddress> {
        var lastError: Exception? = null
        for (resolver in resolvers) {
            try {
                val result = resolver.lookup(hostname)
                if (result.isNotEmpty()) return result
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: java.net.UnknownHostException(hostname)
    }

    companion object {
        @Volatile
        private var instance: ResilientDohDns? = null

        fun get(): ResilientDohDns = instance ?: synchronized(this) {
            instance ?: build().also { instance = it }
        }

        private fun build(): ResilientDohDns {
            // A plain client with no custom DNS, used only to reach the DoH
            // endpoints themselves (their own IPs are hardcoded below so this
            // never needs a DNS lookup to get started).
            val bootstrapClient = OkHttpClient.Builder()
                .connectTimeout(3, TimeUnit.SECONDS)
                .readTimeout(3, TimeUnit.SECONDS)
                .build()

            val cloudflare = DnsOverHttps.Builder().client(bootstrapClient)
                .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
                .bootstrapDnsHosts(
                    InetAddress.getByName("1.1.1.1"),
                    InetAddress.getByName("1.0.0.1")
                )
                .includeIPv6(false)
                .build()

            val google = DnsOverHttps.Builder().client(bootstrapClient)
                .url("https://dns.google/dns-query".toHttpUrl())
                .bootstrapDnsHosts(
                    InetAddress.getByName("8.8.8.8"),
                    InetAddress.getByName("8.8.4.4")
                )
                .includeIPv6(false)
                .build()

            return ResilientDohDns(listOf(Dns.SYSTEM, cloudflare, google))
        }
    }
}
