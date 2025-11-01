package com.example.wavesoffood.momo

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

// =============================
// CREATE (tạo giao dịch)
// =============================
data class MomoCreateRequest(
    val partnerCode: String,
    val partnerName: String,
    val storeId: String?,           // có thể null
    val requestId: String,
    val amount: String,             // chuỗi số (ví dụ "10000")
    val orderId: String,
    val orderInfo: String,
    val redirectUrl: String,        // ví dụ: wavesoffood://momo-callback
    val ipnUrl: String,             // URL server của bạn (nếu có)
    val lang: String = "vi",
    val extraData: String = "",
    val requestType: String = "captureWallet",
    val signature: String
)

data class MomoCreateResponse(
    val partnerCode: String?,
    val requestId: String?,
    val orderId: String?,
    val payUrl: String?,

    // GIỮ TÊN "deeplink" ĐỂ KHỚP PayOutActivity (resp.deeplink)
    @SerializedName("deeplink")
    val deeplink: String?,

    // Dữ liệu QR (nếu MoMo trả về)
    val qrCodeUrl: String?,

    val resultCode: Int,
    val message: String?
)

// =============================
// QUERY (truy vấn trạng thái)
// =============================
data class MomoQueryRequest(
    val partnerCode: String,
    val requestId: String,
    val orderId: String,
    val lang: String = "vi",
    val signature: String
)

data class MomoQueryResponse(
    val partnerCode: String? = null,
    val requestId: String? = null,
    val orderId: String? = null,
    val amount: Long? = null,

    val resultCode: Int,
    val message: String? = null,

    // Một số môi trường trả thêm các trường này:
    val transId: String? = null,
    val payType: String? = null,
    val responseTime: String? = null,

    // Trạng thái giao dịch: SUCCESS / PROCESSING / FAILED
    val transStatus: String? = null,

    // Dự phòng
    val extraData: String? = null
)

// =============================
// Retrofit API
// =============================
interface MomoApi {
    @POST("/v2/gateway/api/create")
    suspend fun create(@Body body: MomoCreateRequest): MomoCreateResponse

    @POST("/v2/gateway/api/query")
    suspend fun query(@Body body: MomoQueryRequest): MomoQueryResponse

    companion object {
        fun create(baseUrl: String): MomoApi {
            // Bắt buộc baseUrl phải kết thúc bằng "/"
            val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }
            val client = OkHttpClient.Builder()
                .addInterceptor(logging)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()

            return Retrofit.Builder()
                .baseUrl(normalized)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(MomoApi::class.java)
        }
    }
}
