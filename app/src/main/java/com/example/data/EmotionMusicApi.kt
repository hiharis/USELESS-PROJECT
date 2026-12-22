package com.example.data

import okhttp3.MultipartBody
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

/**
 * Retrofit API definition matching the Python FastAPI server endpoints.
 */
interface EmotionMusicApi {
    // Uploads a JPEG image with multipart field name "file"
    @Multipart
    @POST("detect")
    suspend fun detectEmotion(@Part file: MultipartBody.Part): DetectResponse

    // Fetches the song list for happy, sad, angry, or neutral
    @GET("songs/{mood}")
    suspend fun getSongs(@Path("mood") mood: String): SongsResponse
}
