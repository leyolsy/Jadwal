package com.example.jadwal.deeplink

import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keeps each import visible across navigation until the user finishes with it. */
class DeeplinkBus {
    class Offer internal constructor(internal val key: String, val inbound: Inbound)

    private val pending = ArrayDeque<Offer>()
    private val head = MutableStateFlow<Offer?>(null)
    val current = head.asStateFlow()

    @Synchronized
    fun offer(raw: String, inbound: Inbound): Boolean {
        val key = raw.trim()
        if (pending.any { it.key == key }) return false
        pending.addLast(Offer(key, inbound))
        head.value = pending.first()
        return true
    }

    @Synchronized
    fun complete(offer: Offer) {
        if (pending.firstOrNull() !== offer) return
        pending.removeFirst()
        head.value = pending.firstOrNull()
    }

    @VisibleForTesting
    @Synchronized
    internal fun pendingCount(): Int = pending.size
}
