package com.clawbot.ai.baselib.util

import android.content.Context
import android.content.Intent
import android.net.Uri

class SchemeUtil {
    companion object {
        /**
         * Skip to application market details page
         *
         * @param context Context
         * @param packageName Application package name
         */
        @JvmStatic
        fun jumpToMarket(context: Context, packageName: String) {
            val intent = Intent(Intent.ACTION_VIEW)
            val manufacturer = MobileManufacturerUtil.getDeviceManufacturer()

            val uri = when (manufacturer) {
                MobileManufacturer.XIAOMI -> {
                    // Xiaomi App Store
                    "https://app.xiaomi.com/details?id=$packageName"
                }

                MobileManufacturer.HUAWEI -> {
                    // Huawei App Store
                    "appmarket://details?id=$packageName"
                }

                MobileManufacturer.HONOR -> {
                    // Honor App Store
                    "market://details?id=$packageName"
                }

                MobileManufacturer.OPPO -> {
                    // OPPO App Store
                    "market://details?id=$packageName"
                }

                MobileManufacturer.VIVO -> {
                    // The Vivo App Store
                    "vivoMarket://details?id=$packageName"
                }

                MobileManufacturer.SAMSUNG -> {
                    // Samsung App Store
                    "samsungapps://ProductDetail/$packageName"
                }

                else -> {
                    ""
                }
            }
            if (manufacturer==MobileManufacturer.XIAOMI){
                try {
                    intent.data = Uri.parse(uri)
                    // testbot/Service context may not be an activity, must be with NEW_TASK
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                } catch (e: Exception) {
                    val fallbackUri = "https://sj.qq.com/appdetail/$packageName"
                    intent.data = Uri.parse(fallbackUri)
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
                return
            }
            if (!uri.isEmpty()) {
                try {
                    intent.data = Uri.parse(uri)
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                } catch (e: Exception) {
                    val fallbackUri = "https://sj.qq.com/appdetail/$packageName"
                    intent.data = Uri.parse(fallbackUri)
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
            } else {
                val fallbackUri = "https://sj.qq.com/appdetail/$packageName"
                intent.data = Uri.parse(fallbackUri)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }

        }
    }

    //    The Mi App Store:
    //    mimarket://details?id=PackageName
    //    The Huawei App Store:
    //    appmarket://details?id=PackageName
    //    The Honor App Store:
    //    market://details?id=PackageName
    //    The OPPO App Store:
    //    market://details?id=PackageName
    //    The Vivo App Store:
    //    vivoMarket://details?id=PackageName
    //    The three-star app store:
    //    samsungapps://ProductDetail/PackageName
}