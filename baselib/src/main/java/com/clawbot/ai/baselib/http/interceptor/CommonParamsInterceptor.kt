package com.clawbot.ai.baselib.http.interceptor

import okhttp3.FormBody
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

class CommonParamsInterceptor : Interceptor {
    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val newRequest: okhttp3.Request

        // Add public parameters
        val commonParams = getCommonParams()

        newRequest = when (originalRequest.body) {
            is FormBody -> {
                // Processing form requests
                val originalFormBody = originalRequest.body as FormBody
                val newFormBodyBuilder = FormBody.Builder()

                // Add the original parameters
                for (i in 0 until originalFormBody.size) {
                    newFormBodyBuilder.addEncoded(
                        originalFormBody.encodedName(i),
                        originalFormBody.encodedValue(i)
                    )
                }

                // Add public parameters
                for ((key, value) in commonParams) {
                    newFormBodyBuilder.add(key, value)
                }

                originalRequest.newBuilder()
                    .method(originalRequest.method, newFormBodyBuilder.build())
                    .build()
            }
            else -> {
                // Handle the URL parameter
                val originalHttpUrl = originalRequest.url
                val urlBuilder = originalHttpUrl.newBuilder()

                // Add public parameters
                for ((key, value) in commonParams) {
                    urlBuilder.addQueryParameter(key, value)
                }

                originalRequest.newBuilder()
                    .url(urlBuilder.build())
                    .build()
            }
        }

        return chain.proceed(newRequest)
    }

    private fun getCommonParams(): Map<String, String> {
        val commonParams = HashMap<String, String>()
        // Add public parameters such as device ID, version number, etc.
        commonParams["platform"] = "android"
        commonParams["version"] = "1.0.0"
        // TODO: Add more public parameters
        return commonParams
    }
}