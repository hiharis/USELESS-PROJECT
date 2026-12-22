package com.example.data

import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Simple result wrapper so the UI gets either data or a friendly error message.
 */
sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String) : ApiResult<Nothing>()
}

/**
 * Handles all network calls to the Python server using Retrofit and OkHttp.
 */
class MoodMusicRepository {

    private val moshi = Moshi.Builder().build()
    private val errorAdapter = moshi.adapter(ApiErrorResponse::class.java)

    // OkHttp client with 60 second timeouts (DeepFace can take a few seconds on first run)
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    // Cache the Retrofit service so we only rebuild it when the user changes the server address
    @Volatile
    private var lastBaseUrl: String? = null

    @Volatile
    private var cachedApi: EmotionMusicApi? = null

    private fun getApi(rawBaseUrl: String): EmotionMusicApi {
        val cleanUrl = rawBaseUrl.trim().trimEnd('/') + "/"
        val existing = cachedApi
        if (existing != null && lastBaseUrl == cleanUrl) return existing

        val retrofit = Retrofit.Builder()
            .baseUrl(cleanUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

        return retrofit.create(EmotionMusicApi::class.java).also {
            lastBaseUrl = cleanUrl
            cachedApi = it
        }
    }

    /** Uploads captured JPEG bytes to POST {baseUrl}/detect as form field "file". */
    suspend fun detectMood(baseUrl: String, jpegBytes: ByteArray): ApiResult<DetectResponse> =
        withContext(Dispatchers.IO) {
            try {
                val body = jpegBytes.toRequestBody("image/jpeg".toMediaType())
                val part = MultipartBody.Part.createFormData("file", "selfie.jpg", body)
                val response = getApi(baseUrl).detectEmotion(part)
                ApiResult.Success(response)
            } catch (e: HttpException) {
                ApiResult.Error(parseErrorDetail(e) ?: "Server error (${e.code()}).")
            } catch (_: IOException) {
                ApiResult.Error("Could not reach the server. Check the address in Settings and make sure it is running.")
            } catch (_: IllegalArgumentException) {
                ApiResult.Error("Invalid server address. Open Settings and enter a URL like http://192.168.1.5:8000.")
            }
        }

    /** Requests songs manually from GET {baseUrl}/songs/{mood}. */
    suspend fun fetchSongs(baseUrl: String, mood: Mood): ApiResult<SongsResponse> =
        withContext(Dispatchers.IO) {
            try {
                val response = getApi(baseUrl).getSongs(mood.apiKey)
                ApiResult.Success(response)
            } catch (e: HttpException) {
                ApiResult.Error(parseErrorDetail(e) ?: "Server error (${e.code()}).")
            } catch (_: IOException) {
                ApiResult.Error("Could not reach the server. Check the address in Settings and make sure it is running.")
            } catch (_: IllegalArgumentException) {
                ApiResult.Error("Invalid server address. Open Settings and enter a URL like http://192.168.1.5:8000.")
            }
        }

    /** Reads FastAPI's JSON error format {"detail": "message"}. */
    private fun parseErrorDetail(exception: HttpException): String? {
        return runCatching {
            val rawBody = exception.response()?.errorBody()?.string() ?: return null
            errorAdapter.fromJson(rawBody)?.detail?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
