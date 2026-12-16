package com.clawbot.ai.baselib.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import com.clawbot.ai.baselib.util.APPPackageUtil
import java.net.NetworkInterface
import java.util.Collections

/**
 * Device Information Services - Core Features that Provide Device Information Acquisition
 */
object DeviceInfoService {

    private const val TAG = "DeviceInfoService"

    /**
     * Obtaining equipment models
     */
    fun getDeviceModel(): String {
        return android.os.Build.MODEL ?: "Unknown"
    }


    /**
     * Get Android ID
     */
    fun getAndroidId(context: Context): String? {
        return try {
            val androidId = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ANDROID_ID
            )
            Log.d(TAG, "Android ID: $androidId")
            androidId
        } catch (e: Exception) {
            Log.e(TAG, "Error getting Android ID", e)
            null
        }
    }

    /**
     * Access to equipment information
     */
    fun getDeviceInfo(context: Context): Map<String, Any?> {
        return try {
            val deviceInfo = mapOf(
                "androidId" to Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ANDROID_ID
                ),
                "brand" to android.os.Build.BRAND,
                "model" to android.os.Build.MODEL,
                "version" to android.os.Build.VERSION.RELEASE,
                "sdkVersion" to android.os.Build.VERSION.SDK_INT
            )
            Log.d(TAG, "Device Info: $deviceInfo")
            deviceInfo
        } catch (e: Exception) {
            Log.e(TAG, "Error getting device info", e)
            emptyMap()
        }
    }

    /**
     * Get the device IP address
     */
    fun getIpAddress(): String? {
        return try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (networkInterface in interfaces) {
                val addresses = Collections.list(networkInterface.inetAddresses)
                for (address in addresses) {
                    if (!address.isLoopbackAddress && address is java.net.Inet4Address) {
                        val hostAddress = address.hostAddress
                        if (hostAddress != null && !hostAddress.startsWith("127.")) {
                            Log.d(TAG, "Device IP Address: $hostAddress")
                            return hostAddress
                        }
                    }
                }
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error getting device IP address", e)
            null
        }
    }

    /**
     * Get application version information
     */
    fun getAppVersion(context: Context): Map<String, Any> {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(
                context.packageName, 0
            )
            val versionName = packageInfo.versionName ?: "1.0"
            val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
            val platform = "android"

            val versionInfo = mapOf(
                "versionName" to versionName,
                "versionCode" to versionCode,
                "platform" to platform,
                "manufacturer" to (android.os.Build.MANUFACTURER ?: "Unknown"),
                "brand" to (android.os.Build.BRAND ?: "Unknown"),
                "product" to (android.os.Build.PRODUCT ?: "Unknown"),
                "device" to (android.os.Build.DEVICE ?: "Unknown"),
                "model" to (android.os.Build.MODEL ?: "Unknown"),

                )
            Log.d(TAG, "App Version: $versionInfo")
            versionInfo
        } catch (e: Exception) {
            Log.e(TAG, "Error getting app version", e)
            mapOf(
                "versionName" to "1.0",
                "versionCode" to 1L,
                "platform" to "android",
                "manufacturer" to (android.os.Build.MANUFACTURER ?: "Unknown"),
                "brand" to (android.os.Build.BRAND ?: "Unknown"),
                "product" to (android.os.Build.PRODUCT ?: "Unknown"),
                "device" to (android.os.Build.DEVICE ?: "Unknown"),
                "model" to (android.os.Build.MODEL ?: "Unknown")
            )
        }
    }

    fun getOtherInfo(): String {
        val deviceInfo = mapOf(
            "hardware" to (android.os.Build.HARDWARE ?: "Unknown"),
            "board" to (android.os.Build.BOARD ?: "Unknown"),
            "display" to (android.os.Build.DISPLAY ?: "Unknown"),
            "fingerprint" to (android.os.Build.FINGERPRINT ?: "Unknown"),
            "host" to (android.os.Build.HOST ?: "Unknown"),
            "id" to (android.os.Build.ID ?: "Unknown"),
            "tags" to (android.os.Build.TAGS ?: "Unknown"),
            "type" to (android.os.Build.TYPE ?: "Unknown"),
            "user" to (android.os.Build.USER ?: "Unknown"),
            "codename" to (android.os.Build.VERSION.CODENAME ?: "Unknown"),
            "incremental" to (android.os.Build.VERSION.INCREMENTAL ?: "Unknown")
        )
        return deviceInfo.toString()
    }

    /**
     * Get the network type
     * @param context Context
     * @return Network Type: wifi/mobile/ethernet/unknown
     */
    fun getNetworkType(context: Context): String {
        return try {
            val connectivityManager =
                context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return "unknown"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = connectivityManager.activeNetwork ?: return "unknown"
                val capabilities =
                    connectivityManager.getNetworkCapabilities(network) ?: return "unknown"
                when {
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile"
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
                    else -> "unknown"
                }
            } else {
                @Suppress("DEPRECATION")
                val networkInfo = connectivityManager.activeNetworkInfo
                when (networkInfo?.type) {
                    ConnectivityManager.TYPE_WIFI -> "wifi"
                    ConnectivityManager.TYPE_MOBILE -> "mobile"
                    ConnectivityManager.TYPE_ETHERNET -> "ethernet"
                    else -> "unknown"
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get network type: ${e.message}", e)
            "unknown"
        }
    }

    /**
     * Type of access environment
     * @return Environment Type: prod/dev
     */
    fun getEnv(): String {
        return if (APPPackageUtil.isAppDebug()) "dev" else "prod"
    }

    /**
     * Get the operating system name
     * @return Operating system name, Android returns "Android"
     */
    fun getOsName(): String {
        return "Android"
    }

    /**
     * Get the operating system version
     * @return Operating system version number
     */
    fun getOsVersion(): String {
        return Build.VERSION.RELEASE
    }

}
