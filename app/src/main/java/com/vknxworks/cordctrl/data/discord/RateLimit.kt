package com.vknxworks.cordctrl.data.discord

import kotlin.math.ceil

/**
 * Discord's HTTP rate limits, handled as the official clients do: every route maps to a bucket
 * (X-RateLimit-Bucket); a bucket with no requests left waits until it resets; a 429 waits for `retry_after` (for
 * everything when it's global). Pure logic with the clock passed in, so it can be tested without waiting.
 */
class Limiter {
    /** The headers that matter, from a response. */
    data class Info(
        val status: Int = 200,
        val bucket: String? = null,
        val limit: Int? = null,
        val remaining: Int? = null,
        /** Seconds until the bucket resets. */
        val resetAfter: Double? = null,
        /** Seconds to wait (429). */
        val retryAfter: Double? = null,
        val global: Boolean = false,
    )

    private class Bucket(var remaining: Int, var resetAt: Long)

    private val routes = HashMap<String, String>()
    private val buckets = HashMap<String, Bucket>()
    private var globalUntil = 0L

    /** How long (ms) to wait before sending on [route] at [now]; 0 to go now (then it's counted). */
    @Synchronized
    fun acquire(route: String, now: Long): Long {
        if (globalUntil > now) return globalUntil - now
        val hash = routes[route] ?: return 0
        val b = buckets[hash] ?: return 0
        if (b.resetAt <= now) {
            // Reset passed: unknown until the next answer, let one through.
            b.resetAt = now + 1000
            b.remaining = 0
            return 0
        }
        if (b.remaining == 0) return b.resetAt - now
        b.remaining -= 1
        return 0
    }

    /** Learns from a response on [route] at [now]. Returns how long to wait before retrying (ms) after a 429. */
    @Synchronized
    fun update(route: String, info: Info, now: Long): Long? {
        info.bucket?.let { hash ->
            routes[route] = hash
            if (info.remaining != null && info.resetAfter != null) {
                buckets[hash] = Bucket(info.remaining, now + ceil(info.resetAfter * 1000).toLong())
            }
        }
        if (info.status != 429) return null
        // Never hammer: at least a quarter second between retries.
        val wait = maxOf(ceil(maxOf(info.retryAfter ?: info.resetAfter ?: 1.0, 0.0) * 1000).toLong(), 250L)
        if (info.global) {
            globalUntil = now + wait
        } else {
            (info.bucket ?: routes[route])?.let { buckets[it] = Bucket(0, now + wait) }
        }
        return wait
    }

    companion object {
        /** A route's key: the method and the path with IDs replaced, except the "major" ones (channel, guild, webhook). */
        fun routeKey(method: String, path: String): String {
            val p = path.substringBefore('?')
            val segs = p.trimStart('/').split('/')
            val out = StringBuilder(method)
            for (i in segs.indices) {
                val s = segs[i]
                out.append('/')
                val prev = if (i > 0) segs[i - 1] else ""
                val major = prev == "channels" || prev == "guilds" || prev == "webhooks"
                when {
                    prev == "reactions" -> out.append(":emoji")
                    s.isNotEmpty() && s.all { it in '0'..'9' } && !major -> out.append(":id")
                    else -> out.append(s)
                }
            }
            return out.toString()
        }
    }
}
