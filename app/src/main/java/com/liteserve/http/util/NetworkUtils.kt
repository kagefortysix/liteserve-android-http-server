package com.liteserve.http.util

import com.liteserve.http.model.BindMode
import com.liteserve.http.model.ServerConfig
import java.net.Inet4Address
import java.net.NetworkInterface

data class NetworkEndpoint(
    val label: String,
    val ip: String,
    val interfaceName: String,
    val isWifi: Boolean
)

object NetworkUtils {

    fun getAvailableIpv4Endpoints(): List<NetworkEndpoint> {
        val result = mutableListOf<NetworkEndpoint>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isVirtual) continue
                val name = nif.name.lowercase()
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        val isWifi = name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan")
                        val label = when {
                            addr.isLoopbackAddress -> "Localhost"
                            name.startsWith("wlan") -> "Wi-Fi"
                            name.startsWith("ap") || name.startsWith("swlan") -> "Hotspot"
                            name.startsWith("eth") || name.startsWith("en") -> "Ethernet"
                            name.startsWith("tun") || name.startsWith("wg") -> "VPN"
                            name.startsWith("rmnet") || name.startsWith("ccmni") -> "Cellular"
                            else -> nif.displayName
                        }
                        result.add(NetworkEndpoint(label, ip, nif.name, isWifi))
                    }
                }
            }
        }
        // Prioritize Wi-Fi/Hotspot, then Ethernet/VPN, then Localhost last
        return result.sortedWith(
            compareBy<NetworkEndpoint>(
                { it.ip == "127.0.0.1" },
                { !it.isWifi },
                { it.label }
            )
        )
    }

    fun getPrimaryWifiIp(): String? {
        val eps = getAvailableIpv4Endpoints()
        return eps.firstOrNull { it.isWifi }?.ip
            ?: eps.firstOrNull { it.ip != "127.0.0.1" }?.ip
    }

    fun resolveBindHost(config: ServerConfig): String {
        return when (config.bindMode) {
            BindMode.ALL_INTERFACES -> "0.0.0.0"
            BindMode.LOCALHOST -> "127.0.0.1"
            BindMode.WIFI_ONLY -> getPrimaryWifiIp() ?: "127.0.0.1"
            BindMode.CUSTOM -> config.customBindAddress.trim().ifEmpty { "0.0.0.0" }
        }
    }

    fun buildAccessUrls(config: ServerConfig, boundAddress: String, port: Int): List<Pair<String, String>> {
        if (config.bindMode == BindMode.LOCALHOST || boundAddress == "127.0.0.1") {
            return listOf("Localhost" to "http://127.0.0.1:$port")
        }
        if (boundAddress.isNotBlank() && boundAddress != "0.0.0.0" && boundAddress != "::") {
            return listOf("Bind IP" to "http://$boundAddress:$port")
        }
        val eps = getAvailableIpv4Endpoints()
        if (eps.isEmpty()) {
            return listOf("Localhost" to "http://127.0.0.1:$port")
        }
        return eps.map { it.label to "http://${it.ip}:$port" }
    }
}
