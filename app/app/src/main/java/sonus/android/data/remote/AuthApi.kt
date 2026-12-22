package sonus.android.data.remote

import sonus.android.data.remote.dto.AuthResponseDto
import sonus.android.data.remote.dto.LoginRequestDto
import sonus.android.data.remote.dto.RefreshTokenRequestDto
import sonus.android.data.remote.dto.RegisterRequestDto
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequestDto): AuthResponseDto

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): AuthResponseDto

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshTokenRequestDto): AuthResponseDto
}
