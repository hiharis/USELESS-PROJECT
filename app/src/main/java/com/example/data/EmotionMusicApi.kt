package com.example.data

import okhttp3.MultipartBody
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

interface EmotionMusicApi {
    @GET("/")
    suspend fun health(): HealthResponse

    @GET("/songs/{mood}")
    suspend fun getSongs(@Path("mood") mood: String): SongsResponse

    @Multipart
    @POST("/detect")
    suspend fun detectEmotion(@Part file: MultipartBody.Part): DetectResponse
}
