package com.shasant.androp.util

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import com.shasant.androp.server.TransferPowerLock

/**
 * Keeps the Android Wi-Fi radio in low-latency / high-performance mode
 * and prevents CPU sleep while a local transfer is actively streaming.
 */
class AndroidTransferPowerLock(context: Context) : TransferPowerLock {

    private val appContext = context.applicationContext
    private var wifiLock: WifiManager.WifiLock? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @Synchronized
    override fun acquire() {
        runCatching {
            val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiLock == null && wifiManager != null) {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wifiManager.createWifiLock(mode, "Androp::HighSpeedTransfer").apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }

        runCatching {
            val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (wakeLock == null && powerManager != null) {
                wakeLock = powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "Androp::TransferWakeLock"
                ).apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                // Safety timeout: 30 minutes max
                wakeLock?.acquire(30 * 60 * 1000L)
            }
        }
    }

    @Synchronized
    override fun release() {
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
    }
}
