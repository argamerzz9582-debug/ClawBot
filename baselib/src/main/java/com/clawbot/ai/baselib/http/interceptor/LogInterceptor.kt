package com.clawbot.ai.baselib.http.interceptor

import com.clawbot.ai.baselib.util.ClawBotLog
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import java.io.IOException

class LogInterceptor : Interceptor {
    private val loggingInterceptor: HttpLoggingInterceptor

    init {
        loggingInterceptor = HttpLoggingInterceptor()
        loggingInterceptor.level = HttpLoggingInterceptor.Level.BODY
    }

    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()


        // Print the request header
        ClawBotLog.i("OkHttp", "Sending headers: ${request.headers}")
        
        // Print request line information
        ClawBotLog.i("OkHttp", "Sending request: ${request.method} ${request.url} ")
        
        // Printed Request Body (Into the Part)
        val requestBody = request.body
        if (requestBody != null) {
            try {
                val buffer = okio.Buffer()
                requestBody.writeTo(buffer)
                val requestBodyString = buffer.readUtf8()
                ClawBotLog.i("OkHttp", "Request body: $requestBodyString")
            } catch (e: Exception) {
                ClawBotLog.e("OkHttp", "Failed to log request body: ${e.message}")
            }
        }
        
        val startTime = System.currentTimeMillis()
        val response = chain.proceed(request)
        val endTime = System.currentTimeMillis()

        // Check if it is a file download request and avoid reading large file contents that cause memory overflow
        val contentType = response.header("Content-Type", "")
        val contentLength = response.header("Content-Length", "-1")?.toLongOrNull() ?: -1
        
        // If it is a large file or APK download, the content of the response body is not read.
        val isLargeFileDownload = contentLength > 10 * 1024 * 1024 || // More than 10MB
                contentType?.contains("application/octet-stream") == true ||
                contentType?.contains("application/vnd.android.package-archive") == true ||
                request.url.toString().endsWith(".apk", ignoreCase = true)
        
        val responseBodyString = if (isLargeFileDownload) {
            "[File Download - Content not logged to prevent memory overflow]"
        } else {
            try {
                response.peekBody(Long.MAX_VALUE).string()
            } catch (e: IllegalStateException) {
                // If the response body has been turned off, the exception is captured and the prompt is returned
                "Response body already closed or consumed"
            } catch (e: Exception) {
                "Error reading response body: ${e.message}"
            }
        }
        
        ClawBotLog.i(
            "OkHttp",
            """
    Received response for ${response.request.url} in ${endTime - startTime}ms
    Status: ${response.code}
    Response body: $responseBodyString
    """.trimIndent()
        )
        return response
    }
}