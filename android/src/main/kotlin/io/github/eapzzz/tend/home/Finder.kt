package io.github.eapzzz.tend.home

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import tend.core.home.Address

/** A Home Assistant that introduced itself on the local network. */
data class Nearby(val name: String, val ways: List<String>)

/** Listens for Home Assistants nearby (mDNS) for as long as somebody collects. */
@Suppress("DEPRECATION") // resolveService works on every Android Tend supports; its successor only from 14 on.
fun nearby(context: Context): Flow<Nearby> = callbackFlow {
    val nsd = context.getSystemService(NsdManager::class.java)
    val queue = ArrayDeque<NsdServiceInfo>()
    var busy = false
    fun next() {
        // One at a time: older Androids refuse a second question while the first is open.
        val s = synchronized(queue) { if (busy) return; queue.removeFirstOrNull()?.also { busy = true } } ?: return
        nsd.resolveService(s, object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, code: Int) { synchronized(queue) { busy = false }; next() }
            override fun onServiceResolved(info: NsdServiceInfo) {
                fun said(key: String) = info.attributes[key]?.decodeToString()?.trimEnd('/')?.takeIf { it.isNotBlank() && Address.safe(it) }
                val host = info.host?.hostAddress?.substringBefore('%')?.let { if (':' in it) "[$it]" else it }
                val ways = listOfNotNull(said("internal_url"), said("base_url"), host?.let { "http://$it:${info.port}" }, said("external_url")).filter(Address::safe).distinct()
                if (ways.isNotEmpty()) trySend(Nearby(info.attributes["location_name"]?.decodeToString()?.takeIf { it.isNotBlank() } ?: info.serviceName, ways))
                synchronized(queue) { busy = false }; next()
            }
        })
    }
    val listener = object : NsdManager.DiscoveryListener {
        override fun onServiceFound(info: NsdServiceInfo) { synchronized(queue) { queue.addLast(info) }; next() }
        override fun onServiceLost(info: NsdServiceInfo) {}
        override fun onDiscoveryStarted(type: String) {}
        override fun onDiscoveryStopped(type: String) {}
        override fun onStartDiscoveryFailed(type: String, code: Int) { close() }
        override fun onStopDiscoveryFailed(type: String, code: Int) {}
    }
    val started = runCatching { nsd.discoverServices("_home-assistant._tcp.", NsdManager.PROTOCOL_DNS_SD, listener) }.isSuccess
    awaitClose { if (started) runCatching { nsd.stopServiceDiscovery(listener) } }
}
