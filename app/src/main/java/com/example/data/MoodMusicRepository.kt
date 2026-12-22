package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

class MoodMusicRepository(private val context: Context) {

    private val moshi = Moshi.Builder().build()
    private val errorAdapter = moshi.adapter(ApiErrorResponse::class.java)

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedApi: EmotionMusicApi? = null

    private fun apiFor(baseUrl: String): EmotionMusicApi {
        val normalized = MoodPreferences.normalizeServerUrl(baseUrl) + "/"
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == normalized) return existing

        val retrofit = Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        val created = retrofit.create(EmotionMusicApi::class.java)
        cachedBaseUrl = normalized
        cachedApi = created
        return created
    }

    suspend fun checkHealth(baseUrl: String): ServerStatus = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            val response = apiFor(baseUrl).health()
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            ServerStatus.Connected(statusText = response.status, latencyMs = latency)
        } catch (e: HttpException) {
            ServerStatus.Offline("HTTP ${e.code()}: ${extractDetail(e) ?: e.message()}")
        } catch (e: IOException) {
            ServerStatus.Offline("Unreachable (${e.localizedMessage ?: "connection refused"})")
        } catch (e: IllegalArgumentException) {
            ServerStatus.Offline("Invalid server URL")
        }
    }

    suspend fun fetchPlaylist(baseUrl: String, mood: Mood): PlaylistResult = withContext(Dispatchers.IO) {
        try {
            val response = apiFor(baseUrl).getSongs(mood.apiKey)
            val resolvedMood = Mood.fromApiKey(response.mood)
            PlaylistResult(
                mood = resolvedMood,
                songs = response.songs.ifEmpty { BundledCatalog.playlist(resolvedMood) },
                isLiveServer = true,
            )
        } catch (e: HttpException) {
            PlaylistResult(
                mood = mood,
                songs = BundledCatalog.playlist(mood),
                isLiveServer = false,
                errorNote = extractDetail(e) ?: "Server returned HTTP ${e.code()}",
            )
        } catch (e: Exception) {
            PlaylistResult(
                mood = mood,
                songs = BundledCatalog.playlist(mood),
                isLiveServer = false,
                errorNote = e.localizedMessage ?: "Server unreachable",
            )
        }
    }

    suspend fun detectEmotion(baseUrl: String, imageUri: Uri): DetectResult = withContext(Dispatchers.IO) {
        val imageBytes = readAndCompressImage(imageUri)
            ?: return@withContext DetectResult.Failure(
                message = "Could not read the selected image. Please try another photo.",
                httpCode = 400,
            )

        val requestBody = imageBytes.toRequestBody("image/jpeg".toMediaType())
        val multipart = MultipartBody.Part.createFormData(
            name = "file",
            filename = "face_scan.jpg",
            body = requestBody,
        )

        try {
            val response = apiFor(baseUrl).detectEmotion(multipart)
            val mappedMood = Mood.fromApiKey(response.mood)
            DetectResult.Success(
                emotion = response.emotion.replaceFirstChar { it.uppercase() },
                mood = mappedMood,
                songs = response.songs.ifEmpty { BundledCatalog.playlist(mappedMood) },
            )
        } catch (e: HttpException) {
            val detail = extractDetail(e)
            val message = when (e.code()) {
                422 -> detail ?: "No face found. Try again in better light."
                400 -> detail ?: "Invalid image format. Please choose another photo."
                else -> detail ?: "Server error (HTTP ${e.code()})"
            }
            DetectResult.Failure(message = message, httpCode = e.code())
        } catch (_: IOException) {
            DetectResult.Failure(
                message = "Could not reach ${MoodPreferences.normalizeServerUrl(baseUrl)}. Start your FastAPI backend or update the URL in Server settings.",
                isUnreachable = true,
            )
        } catch (e: IllegalArgumentException) {
            DetectResult.Failure(
                message = e.localizedMessage ?: "Invalid server URL.",
                isUnreachable = true,
            )
        }
    }

    private fun extractDetail(exception: HttpException): String? {
        return runCatching {
            val raw = exception.response()?.errorBody()?.string() ?: return null
            errorAdapter.fromJson(raw)?.detail?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /**
     * Safely decodes and scales down large photos to JPEG bytes for fast /detect upload.
     * Note: We preserve raw JPEG directly if small, or re-encode with bounded max dimension.
     * Backend handles EXIF orientation transpose via ImageOps.exif_transpose.
     */
    private fun readAndCompressImage(uri: Uri): ByteArray? {
        return runCatching {
            val resolver = context.contentResolver
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                return resolver.openInputStream(uri)?.use { it.readBytes() }
            }

            // If image is already compact, send original bytes verbatim to preserve EXIF orientation
            val maxDim = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
            if (maxDim <= 1280) {
                val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                if (rawBytes != null && rawBytes.size <= 2_500_000) {
                    return rawBytes
                }
            }

            var sampleSize = 1
            while (maxDim / sampleSize > 1280) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                bitmap.recycle()
                out.toByteArray()
            }
        }.getOrNull()
    }
}
