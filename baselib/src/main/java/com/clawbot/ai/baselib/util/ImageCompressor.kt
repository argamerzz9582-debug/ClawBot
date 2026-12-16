package com.clawbot.ai.baselib.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * Compression of image quality file enumeration
 *
 * It is used to manage image compression parameters uniformly, ensuring that the call points use a consistent compression configuration.
 * Subsequently, it can be extended to intelligent scaling based on the target pixel volume.
 *
 * @param scale scale (0-1)
 * @param quality JPEG compression quality (1-100)
 * @param bypassThreshold pixel threshold, lower than this value not scaled (0 = unconditional compression)
 */
enum class ImageQuality(
    val scale: Float,
    val quality: Int,
    val bypassThreshold: Long
) {
    /**
     * Original - Uncompressed
     */
    ORIGINAL(1.0f, 100, Long.MAX_VALUE),

    /**
     * High quality - accessories suitable for the need to retain more image details
     */
    HIGH(0.75f, 100, ImageCompressor.RESIZE_BYPASS_PIXEL_THRESHOLD),

    /**
     * Medium Quality - Default Picture Attachment
     */
    MEDIUM(0.5f, 100, ImageCompressor.RESIZE_BYPASS_PIXEL_THRESHOLD),

    /**
     * Low quality - fast transmission or multi-map scene
     */
    LOW(0.35f, 90, ImageCompressor.RESIZE_BYPASS_PIXEL_THRESHOLD),

    /**
     * Summary quality - Task summary screenshot, extremely low traffic
     */
    SUMMARY(0.5f, 90, 0L);

    companion object {
        /**
         * Default Compression Quality
         */
        val DEFAULT = MEDIUM
    }
}

/**
 * Image attachment compression tool.
 *
 * The decoding, scaling, and compression capabilities that provide Base64 images are mainly used to reduce the volume of images sent to the model.
 * Contains intelligent skip mechanism (pixel too little is not compressed) and detailed dimensional metadata returns.
 */
object ImageCompressor {

    private const val TAG = "ImageCompressor"
    private const val JPEG_DATA_URI_PREFIX = "data:image/jpeg;base64,"
    private const val BASE64_ENCODE_FLAGS = Base64.NO_WRAP

    /**
     * The default pixel threshold: Less than 1.2MP does not scale, to avoid small screen screenshots or croppings too blurred
     */
    const val RESIZE_BYPASS_PIXEL_THRESHOLD = 1_200_000L

    /**
     * Scale only Bitmap's result data classes
     * @param bitmap Scaled Bitmap (recycled by the caller)
     * @param appliedScale Scaling in real-world applications (1.0f if scaling is skipped)
     * @param originalWidth Original image width
     * @param originalHeight height of the original image
     * @param scaledWidth zoom after image width
     * @param scaledHeight zooming image height
     */
    data class ScaleResult(
        val bitmap: Bitmap,
        val appliedScale: Float,
        val originalWidth: Int,
        val originalHeight: Int,
        val scaledWidth: Int,
        val scaledHeight: Int
    )

    /**
     * Compression of the result data class (for generating Base64)
     * @param base64 compressed/processed Base64 string
     * @param appliedScale Scaling ratio for practical application (1.0f if you skip compression)
     * @param originalWidth Original image width
     * @param originalHeight height of the original image
     * @param compressedWidth After compression image width
     * @param compressedHeight height after compression
     */
    data class CompressResult(
        val base64: String,
        val appliedScale: Float,
        val originalWidth: Int,
        val originalHeight: Int,
        val compressedWidth: Int,
        val compressedHeight: Int
    )

    // ==================== only scaling Bitmap (not generated Base64) ====================

    /**
     * Zoom only Bitmap and do not generate Base64
     *
     * Note: This function does not recycle the incoming Bitmap, and the caller manages the original Bitmap lifecycle on its own.
     * The returned zoom Bitmap is also reclaimed by the caller.
     *
     * @param bitmap Original Bitmap (recycled by the caller)
     * @param scale Target scaling (0-1, default 0.5)
     * @param bypassThreshold pixel threshold, lower than this value is not scaled (default 1.2MP). Set to 0 for unconditional scaling
     * @return Scaling results, including the scaled Bitmap and meta-information
     */
    @JvmStatic
    @JvmOverloads
    fun scaleBitmap(
        bitmap: Bitmap,
        scale: Float = 0.5f,
        bypassThreshold: Long = RESIZE_BYPASS_PIXEL_THRESHOLD
    ): ScaleResult {
        val originalWidth = bitmap.width
        val originalHeight = bitmap.height
        val pixelCount = originalWidth.toLong() * originalHeight.toLong()

        // scale >= 1 or when the number of pixels is lower than the threshold, do not scale, return the original bitmap
        if (scale >= 1f || pixelCount < bypassThreshold) {
            return ScaleResult(
                bitmap = bitmap,
                appliedScale = 1f,
                originalWidth = originalWidth,
                originalHeight = originalHeight,
                scaledWidth = originalWidth,
                scaledHeight = originalHeight
            )
        }

        val newWidth = (originalWidth * scale).toInt().coerceAtLeast(1)
        val newHeight = (originalHeight * scale).toInt().coerceAtLeast(1)

        val resized = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)

        ClawBotLog.d(TAG, "Bitmap scaled: ${originalWidth}x${originalHeight} -> ${newWidth}x${newHeight}, scale=$scale")

        return ScaleResult(
            bitmap = resized,
            appliedScale = scale,
            originalWidth = originalWidth,
            originalHeight = originalHeight,
            scaledWidth = newWidth,
            scaledHeight = newHeight
        )
    }

    /**
     * Scale Bitmap with preset quality gears
     */
    @JvmStatic
    fun scaleBitmap(bitmap: Bitmap, quality: ImageQuality): ScaleResult {
        return scaleBitmap(bitmap, quality.scale, quality.bypassThreshold)
    }

    // ==================== compresses Bitmap and generates Base64 ====================

    /**
     * Compress Bitmap images and generate Base64 (not reserved)
     *
     * Note: This function does not recover the incoming Bitmap, and the caller must manage the Bitmap lifecycle on its own.
     *
     * @param bitmap Original Bitmap (recycled by the caller)
     * @param scale Target scaling (0-1, default 0.5)
     * @param quality JPEG compression quality (1-100, default 100)
     * @param bypassThreshold pixel threshold, lower than this value is not scaled (default 1.2MP). Set to 0 for unconditional compression
     * @return Compression results, including compressed Base64 and meta-information
     */
    @JvmStatic
    @JvmOverloads
    fun compressBitmapImage(
        bitmap: Bitmap,
        scale: Float = 0.5f,
        quality: Int = 100,
        bypassThreshold: Long = RESIZE_BYPASS_PIXEL_THRESHOLD
    ): CompressResult {
        val originalWidth = bitmap.width
        val originalHeight = bitmap.height
        val pixelCount = originalWidth.toLong() * originalHeight.toLong()

        // scale >= 1 or when the number of pixels is lower than the threshold, do not scale
        if (scale >= 1f || pixelCount < bypassThreshold) {
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            val base64 = Base64.encodeToString(outputStream.toByteArray(), BASE64_ENCODE_FLAGS)
            return CompressResult(
                base64 = JPEG_DATA_URI_PREFIX + base64,
                appliedScale = 1f,
                originalWidth = originalWidth,
                originalHeight = originalHeight,
                compressedWidth = originalWidth,
                compressedHeight = originalHeight
            )
        }

        val newWidth = (originalWidth * scale).toInt().coerceAtLeast(1)
        val newHeight = (originalHeight * scale).toInt().coerceAtLeast(1)

        val resized = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
        val outputStream = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
        val resizedBase64 = Base64.encodeToString(outputStream.toByteArray(), BASE64_ENCODE_FLAGS)

        ClawBotLog.d(TAG, "Bitmap compressed: ${originalWidth}x${originalHeight} -> ${newWidth}x${newHeight}, scale=$scale")

        // Recycle the resized bitmap created internally (if different from the original bitmap)
        if (resized != bitmap && !resized.isRecycled) {
            resized.recycle()
        }

        return CompressResult(
            base64 = JPEG_DATA_URI_PREFIX + resizedBase64,
            appliedScale = scale,
            originalWidth = originalWidth,
            originalHeight = originalHeight,
            compressedWidth = newWidth,
            compressedHeight = newHeight
        )
    }

    /**
     * Compress Bitmap with default quality gears and generate Base64
     */
    @JvmStatic
    fun compressBitmapImage(bitmap: Bitmap, quality: ImageQuality): CompressResult {
        return compressBitmapImage(bitmap, quality.scale, quality.quality, quality.bypassThreshold)
    }

    // ==================== compression Base64 image ====================

    /**
     * Compressing Base64 encoded images
     *
     * @param base64String Original Base64 image string (with data:image/xxx; base64, prefixed)
     * @param scale Target scaling (0-1, default 0.5)
     * @param quality JPEG compression quality (1-100, default 100)
     * @param bypassThreshold pixel threshold, lower than this value is not scaled (default 1.2MP). Set to 0 for unconditional compression (no threshold)
     * @return Compression results, including compressed Base64 and meta-information
     */
    @JvmStatic
    @JvmOverloads
    fun compressBase64Image(
        base64String: String,
        scale: Float = 0.5f,
        quality: Int = 100,
        bypassThreshold: Long = RESIZE_BYPASS_PIXEL_THRESHOLD
    ): CompressResult {
        // scale >= 1 without scaling, go back to the original
        if (scale >= 1f) {
            return parseAndReturnOriginal(base64String)
        }

        return try {
            // Remove data: image/xxx; base64, prefixed
            val cleanBase64 = extractNormalizedBase64Payload(base64String)
            val imageBytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                ?: return parseAndReturnOriginal(base64String)

            val originalWidth = bitmap.width
            val originalHeight = bitmap.height
            val pixelCount = originalWidth.toLong() * originalHeight.toLong()

            // Skip-scaling when the number of pixels is below the threshold
            if (pixelCount < bypassThreshold) {
                ClawBotLog.d(TAG, "Skip resize: ${originalWidth}x${originalHeight} (${pixelCount} px) < $bypassThreshold px")
                if (!bitmap.isRecycled) bitmap.recycle()
                return CompressResult(
                    base64 = normalizeBase64ImageString(base64String),
                    appliedScale = 1f,
                    originalWidth = originalWidth,
                    originalHeight = originalHeight,
                    compressedWidth = originalWidth,
                    compressedHeight = originalHeight
                )
            }

            val newWidth = (originalWidth * scale).toInt().coerceAtLeast(1)
            val newHeight = (originalHeight * scale).toInt().coerceAtLeast(1)

            val resized = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
            val outputStream = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            val resizedBytes = outputStream.toByteArray()
            val resizedBase64 = Base64.encodeToString(resizedBytes, BASE64_ENCODE_FLAGS)

            ClawBotLog.d(TAG, "Compressed: ${originalWidth}x${originalHeight} -> ${newWidth}x${newHeight}, scale=$scale, quality=$quality, bypassThreshold=$bypassThreshold")

            // Recycled Bitmap
            if (bitmap != resized && !bitmap.isRecycled) {
                bitmap.recycle()
            }
            if (!resized.isRecycled) {
                resized.recycle()
            }

            // Preserve the original prefix
            val finalBase64 = if (base64String.contains(",")) {
                base64String.substringBefore(",") + "," + resizedBase64
            } else {
                resizedBase64
            }

            CompressResult(
                base64 = finalBase64,
                appliedScale = scale,
                originalWidth = originalWidth,
                originalHeight = originalHeight,
                compressedWidth = newWidth,
                compressedHeight = newHeight
            )
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "Failed to compress image: ${e.message}", e)
            parseAndReturnOriginal(base64String)
        }
    }

    /**
     * Compress Base64 images with preset quality gears
     */
    @JvmStatic
    fun compressBase64Image(base64String: String, quality: ImageQuality): CompressResult {
        return compressBase64Image(base64String, quality.scale, quality.quality, quality.bypassThreshold)
    }


    /**
     * Analyze the original image size and return an uncompressed result
     */
    private fun parseAndReturnOriginal(base64String: String): CompressResult {
        var width = 0
        var height = 0
        try {
            val cleanBase64 = extractNormalizedBase64Payload(base64String)
            val imageBytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, options)
            width = options.outWidth
            height = options.outHeight
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "Failed to parse image dimensions: ${e.message}", e)
        }
        return CompressResult(
            base64 = normalizeBase64ImageString(base64String),
            appliedScale = 1f,
            originalWidth = width,
            originalHeight = height,
            compressedWidth = width,
            compressedHeight = height
        )
    }

    private fun extractNormalizedBase64Payload(base64String: String): String {
        val payload = base64String.substringAfter(",", base64String)
        return payload.filterNot(Char::isWhitespace)
    }

    private fun normalizeBase64ImageString(base64String: String): String {
        val separatorIndex = base64String.indexOf(',')
        val normalizedPayload = extractNormalizedBase64Payload(base64String)
        return if (separatorIndex >= 0) {
            base64String.substring(0, separatorIndex + 1) + normalizedPayload
        } else {
            normalizedPayload
        }
    }
}
