package com.example.player

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter
import android.os.Build
import android.provider.Settings

data class OutputRouteInfo(
    val name: String,
    val typeLabel: String,
    val isActive: Boolean,
    val isWirelessOrExternal: Boolean
)

/**
 * Inspects real Android audio/display output routes via AudioManager and MediaRouter,
 * and opens system Wireless Display / Cast settings cleanly.
 */
object CastAndRouteHelper {

    fun discoverActiveRoutes(context: Context): List<OutputRouteInfo> {
        val routes = mutableListOf<OutputRouteInfo>()
        try {
            val router = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
            val selected = router?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO or MediaRouter.ROUTE_TYPE_LIVE_AUDIO)
            val count = router?.routeCount ?: 0
            for (i in 0 until count) {
                val route = router?.getRouteAt(i) ?: continue
                val name = route.getName(context)?.toString()?.takeIf { it.isNotBlank() } ?: continue
                val desc = route.description?.toString() ?: "Audio / Display"
                val isSelected = selected != null && route == selected
                val isExternal = route != router.defaultRoute
                routes.add(
                    OutputRouteInfo(
                        name = name,
                        typeLabel = desc,
                        isActive = isSelected,
                        isWirelessOrExternal = isExternal
                    )
                )
            }
        } catch (_: Throwable) {
        }

        // Also inspect connected AudioDeviceInfo outputs (Bluetooth, HDMI, USB, Speaker)
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            for (dev in outputs) {
                val typeName = when (dev.type) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth Audio"
                    AudioDeviceInfo.TYPE_HDMI,
                    AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI / TV Display"
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headset"
                    AudioDeviceInfo.TYPE_USB_DEVICE,
                    AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Audio"
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Device Speaker"
                    else -> continue
                }
                val productName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: typeName
                } else {
                    typeName
                }
                if (routes.none { it.name.equals(productName, ignoreCase = true) }) {
                    routes.add(
                        OutputRouteInfo(
                            name = productName,
                            typeLabel = typeName,
                            isActive = dev.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER && routes.none { it.isActive },
                            isWirelessOrExternal = dev.type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        )
                    )
                }
            }
        } catch (_: Throwable) {
        }

        if (routes.isEmpty()) {
            routes.add(
                OutputRouteInfo(
                    name = "Device Speaker",
                    typeLabel = "Built-in Audio Output",
                    isActive = true,
                    isWirelessOrExternal = false
                )
            )
        }
        return routes
    }

    fun openSystemCastSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_CAST_SETTINGS),
            Intent("android.settings.WIFI_DISPLAY_SETTINGS"),
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return true
            }
        }
        return false
    }
}
