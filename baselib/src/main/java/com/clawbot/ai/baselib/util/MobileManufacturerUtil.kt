package com.clawbot.ai.baselib.util

import android.os.Build

/**
 * Mobile phone manufacturers enumeration class
 */
enum class MobileManufacturer {
    HUAWEI,     // Huawei
    XIAOMI,     // Xiaomi
    OPPO,       // OPPO
    VIVO,       // vivo
    SAMSUNG,    // Three stars
    MEIZU,      // Meizu
    ONEPLUS,    // One plus
    REALME,     // realme
    HONOR,      // Glory
    OTHER       // Other manufacturers
}

/**
 * Mobile phone manufacturers tools
 */
class MobileManufacturerUtil {

    companion object {
        /**
         * Get the manufacturer enumeration of the current equipment
         *
         * @return MobileManufacturer enumeration
         */
        @JvmStatic
        fun getDeviceManufacturer(): MobileManufacturer {
            val manufacturer = Build.MANUFACTURER?.lowercase() ?: ""
            val brand = Build.BRAND?.lowercase() ?: ""

            return when {
                isHuawei(manufacturer, brand) -> MobileManufacturer.HUAWEI
                isXiaomi(manufacturer, brand) -> MobileManufacturer.XIAOMI
                isOppo(manufacturer, brand) -> MobileManufacturer.OPPO
                isVivo(manufacturer, brand) -> MobileManufacturer.VIVO
                isSamsung(manufacturer, brand) -> MobileManufacturer.SAMSUNG
                isMeizu(manufacturer, brand) -> MobileManufacturer.MEIZU
                isOnePlus(manufacturer, brand) -> MobileManufacturer.ONEPLUS
                isRealme(manufacturer, brand) -> MobileManufacturer.REALME
                isHonor(manufacturer, brand) -> MobileManufacturer.HONOR
                else -> MobileManufacturer.OTHER
            }
        }

        /**
         * Determine if it is Huawei equipment
         */
        private fun isHuawei(manufacturer: String, brand: String): Boolean {
            return manufacturer.contains("huawei") || brand.contains("huawei")
        }

        /**
         * Determine if it is a millet equipment
         */
        private fun isXiaomi(manufacturer: String, brand: String): Boolean {
            return manufacturer.contains("xiaomi") || brand.contains("xiaomi") ||
                    manufacturer.contains("redmi") || brand.contains("redmi")
        }

        /**
         * Determine if it is an OPPO device
         */
        private fun isOppo(manufacturer: String, brand: String): Boolean {
            return manufacturer.contains("oppo") || brand.contains("oppo")
        }

        /**
         * Determine if it is a vivo device
         */
        private fun isVivo(manufacturer: String, brand: String): Boolean {
            return manufacturer.contains("vivo") || brand.contains("vivo")
        }

        /**
         * Determine if it is a three-star device
         */
        private fun isSamsung(manufacturer: String, brand: String): Boolean {
            return manufacturer.contains("samsung") || brand.contains("samsung")
        }

        /**
         * Determine if it is Meizu equipment
         */
        private fun isMeizu(manufacturer: String, brand: String): Boolean {
            return manufacturer.contains("meizu") || brand.contains("meizu") ||
                    manufacturer.contains("\u9b45\u65cf") || brand.contains("\u9b45\u65cf")
        }

        /**
         * Determine if it is a one plus device
         */
        private fun isOnePlus(manufacturer: String, brand: String): Boolean {
            return manufacturer.contains("oneplus") || brand.contains("oneplus")
        }

        /**
         * Determine if it is a realme device
         */
        private fun isRealme(manufacturer: String, brand: String): Boolean {
            return manufacturer.contains("realme") || brand.contains("realme")
        }

        /**
         * Determine if it is a glory device
         */
        private fun isHonor(manufacturer: String, brand: String): Boolean {
            return manufacturer.contains("honor") || brand.contains("honor") ||
                    manufacturer.contains("honour") || brand.contains("honour")
        }

        /**
         * Check if the current device is a designated manufacturer
         *
         * @param manufacturer enumeration
         * @return Boolean is matched
         */
        @JvmStatic
        fun isManufacturer(manufacturer: MobileManufacturer): Boolean {
            return getDeviceManufacturer() == manufacturer
        }

        /**
         * Check if the current equipment is Huawei series (including glory)
         */
        @JvmStatic
        fun isHuaweiSeries(): Boolean {
            val current = getDeviceManufacturer()
            return current == MobileManufacturer.HUAWEI || current == MobileManufacturer.HONOR
        }

        /**
         * Check if the current equipment is millet series (including red rice)
         */
        @JvmStatic
        fun isXiaomiSeries(): Boolean {
            val current = getDeviceManufacturer()
            return current == MobileManufacturer.XIAOMI || 
                   Build.BRAND?.lowercase()?.contains("redmi") == true ||
                   Build.MANUFACTURER?.lowercase()?.contains("redmi") == true
        }
    }
}