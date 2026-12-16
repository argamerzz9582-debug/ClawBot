package com.clawbot.ai.baselib.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import android.util.Base64
import androidx.annotation.RequiresApi
import com.clawbot.ai.baselib.Constants
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object ImageUtils {
    /**
     * Decoded from Base64 string to Bitmap
     * @param imageBase64 Base64 encoded image string
     * @return Bitmap after decoding
     * @throws IllegalStateException If the decoding fails
     */
    fun decodeBase64ToBitmap(imageBase64: String): Bitmap {
        val cleanBase64 = imageBase64.replace("data:image/jpeg;base64,", "")
        val byteArray = Base64.decode(cleanBase64, Base64.DEFAULT)
        return BitmapFactory.decodeByteArray(byteArray, 0, byteArray.size)
            ?: throw IllegalStateException("Failed to decode bitmap from base64 string")
    }

    /**
     * Determine whether the bitmap is mostly a single color (sure color detection)
     * @param bitmap Bitmap to check
     * @param threshold percentage (0.0-1.0, by default.0.70It means that 70% of the pixels are of the same color.
     * @param sampleRate Sampling rate, default 10, sampling once every 10 pixels
     * @return Return true means that most pixels are a single color
     */
    fun isMostlySingleColor(
        bitmap: Bitmap, threshold: Float = 0.70f, sampleRate: Int = 10
    ): Boolean {
        val totalPixels = (bitmap.width / sampleRate) * (bitmap.height / sampleRate)
        if (totalPixels <= 0) return false

        val colorCount = mutableMapOf<Int, Int>()

        // Sampling statistical color distribution
        for (x in 0 until bitmap.width step sampleRate) {
            for (y in 0 until bitmap.height step sampleRate) {
                val pixel = bitmap.getPixel(x, y)
                colorCount[pixel] = colorCount.getOrDefault(pixel, 0) + 1
            }
        }

        // Find the color with the highest frequency and the number of occurrences
        val maxCount = colorCount.values.maxOrNull() ?: 0
        // Calculate the proportion, if the highest frequency of the color ratio exceeds the threshold, it is considered to be a solid color.
        val ratio = maxCount.toFloat() / totalPixels
        return ratio >= threshold
    }

    /**
     * Determine whether most of the bitmap is #A0A0A0 or above color value, and the RGB color value difference does not exceed 10
     * @param bitmap Bitmap to check
     * @param thresholdPercent The threshold percentage (0.0-1.0), the default 0.90, indicating that 90% of the pixels meet the conditions
     * @return Return true means that most pixels are #A0A0A0 or higher and have similar RGB color values
     */
    fun isMostlyLightBackground(
        bitmap: Bitmap,
        thresholdPercent: Float = 0.90f
    ): Boolean {
        if (bitmap.isRecycled) {
            return false
        }

        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) {
            return false
        }

        // RGB value of #A0A0A0 (160, 160, 160)
        val thresholdRgb = 160

        // Exclude the top 5% and bottom 5% of the area and only detect the 90% in the middle
        val topBoundary = (height * 0.05f).toInt()
        val bottomBoundary = (height * 0.95f).toInt()

        // For improved performance, use sampling checks (sampled once for every 3 pixels, balancing performance and accuracy)
        val sampleRate = 3

        var validPixelCount = 0
        var totalPixelCount = 0

        // Detect 90% of the area in the middle
        for (y in topBoundary until bottomBoundary step sampleRate) {
            for (x in 0 until width step sampleRate) {
                totalPixelCount++
                val pixel = bitmap.getPixel(x, y)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)

                // Determine whether the RGB value is >=160 (#A0A0A0 or higher)
                val isAboveA0A0A0 = r >= thresholdRgb && g >= thresholdRgb && b >= thresholdRgb

                // The difference between RGB color values is not more than 10 (judgment whether it is close to gray/light color, avoid color area)
                val maxRgb = maxOf(r, g, b)
                val minRgb = minOf(r, g, b)
                val rgbDifference = maxRgb - minRgb
                val isLowRgbDifference = rgbDifference <= 10

                // At the same time, the difference between #A0A0A0 or higher and RGB color values does not exceed 10
                if (isAboveA0A0A0 && isLowRgbDifference) {
                    validPixelCount++
                }
            }
        }

        // If the pixel ratio that meets the conditions exceeds the threshold, return true
        if (totalPixelCount > 0) {
            val validRatio = validPixelCount.toFloat() / totalPixelCount
            return validRatio >= thresholdPercent
        }

        return false
    }

    fun isMostlyBlackScreen(bitmap: Bitmap, threshold: Float = 0.80f): Boolean {
        var blackPixelCount = 0
        val totalPixels = bitmap.width * bitmap.height

        for (x in 0 until bitmap.width step 10) { // Sampling detection for improved performance
            for (y in 0 until bitmap.height step 10) {
                val pixel = bitmap.getPixel(x, y)
                if (pixel == Color.BLACK) {
                    blackPixelCount++
                }
            }
        }

        return (blackPixelCount.toFloat() * 100 / totalPixels) > threshold
    }

    /**
     * Detect whether the left or right 1/5 area is a large area of solid color
     * For detecting screenshots in page switching (usually a solid color area appears when the page is switched)
     * @param bitmap Bitmap to check
     * @param threshold percentage (0.0-1.0, by default.0.70It means that 70% of the pixels are of the same color.
     * @param sampleRate Sampling rate, default 10, sampling once every 10 pixels
     * @param checkLeft Detects the left area, true detects the left side, false detects the right side
     * @return Returns true means that the solid color area is detected (possibly in the page switch)
     */
    fun isSideRegionMostlySingleColor(
        bitmap: Bitmap,
        threshold: Float = 0.95f,
        sampleRate: Int = 10,
        checkLeft: Boolean = true
    ): Boolean {
        if (bitmap.isRecycled) {
            return false
        }

        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) {
            return false
        }

        // Calculate the width of 1/5 of the area
        val regionWidth = width / 5
        if (regionWidth <= 0) {
            return false
        }

        // Determining the scope of the detection area
        val startX = if (checkLeft) 0 else (width - regionWidth)
        val endX = if (checkLeft) regionWidth else width

        // Calculate the total number of pixels after sampling
        val sampledWidth = (endX - startX) / sampleRate
        val sampledHeight = height / sampleRate
        val totalPixels = sampledWidth * sampledHeight
        if (totalPixels <= 0) {
            return false
        }

        val colorCount = mutableMapOf<Int, Int>()

        // Sampling statistical color distribution (detect only the left or right 1/5 region)
        for (x in startX until endX step sampleRate) {
            for (y in 0 until height step sampleRate) {
                val pixel = bitmap.getPixel(x, y)
                colorCount[pixel] = colorCount.getOrDefault(pixel, 0) + 1
            }
        }

        // Find the color with the highest frequency and the number of occurrences
        val maxCount = colorCount.values.maxOrNull() ?: 0
        // Calculate the proportion, if the highest frequency of the color ratio exceeds the threshold, it is considered to be a solid color.
        val ratio = maxCount.toFloat() / totalPixels
        return ratio >= threshold
    }

    /**
     * Detect whether the left or right 1/5 area is a large area of solid color (while detecting both sides)
     * Used to detect screenshots in page switching
     * @param bitmap Bitmap to check
     * @param threshold percentage (0.0-1.0, by default.0.70It means that 70% of the pixels are of the same color.
     * @param sampleRate Sampling rate, default 10, sampling once every 10 pixels
     * @return Returns true means that either the left or right area detects solid color (possibly in the page switch)
     */
    fun isEitherSideMostlySingleColor(
        bitmap: Bitmap,
        threshold: Float = 0.70f,
        sampleRate: Int = 10
    ): Boolean {
        // Detects pure color in either the left or right.
        return isSideRegionMostlySingleColor(bitmap, threshold, sampleRate, checkLeft = true) ||
                isSideRegionMostlySingleColor(bitmap, threshold, sampleRate, checkLeft = false)
    }

    fun bitmapToJpegBase64(bitmap: Bitmap): String {
        val byteArrayOutputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, byteArrayOutputStream)
        val byteArray = byteArrayOutputStream.toByteArray()
        // NO_WRAP: DEFAULT will insert a newline, llama.cpp and other strict backend decoding data URI will report
        // "Failed to load image or audio file"
        var base64 = Base64.encodeToString(byteArray, Base64.NO_WRAP)
        base64 = "data:image/jpeg;base64,$base64"
        return base64
    }

    fun base64ToBitmap(base64: String): Bitmap {
        val byteArray = Base64.decode(base64.replace("data:image/jpeg;base64,", ""), Base64.DEFAULT)
        return BitmapFactory.decodeByteArray(byteArray, 0, byteArray.size)
    }

    fun bitmapToFile(context: Context, bitmap: Bitmap): String {
        val fileName = "${Constants.SCREENSHOT_PREFIX}${System.currentTimeMillis()}.jpg"
        val file = File(Constants.SCREENSHOT_DIR, fileName)
        return ImageUtils.bitmapToFile(context, bitmap, file)
    }

    fun bitmapToFile(context: Context, bitmap: Bitmap, file: File): String {

        FileOutputStream(file).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 50, fos)
        }

        return file.absolutePath
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun convertToSoftwareBitmap(hardwareBitmap: Bitmap): Bitmap {
        if (hardwareBitmap.config == Bitmap.Config.HARDWARE) {
            return hardwareBitmap.copy(Bitmap.Config.ARGB_8888, false)
        }
        return hardwareBitmap
    }



}

