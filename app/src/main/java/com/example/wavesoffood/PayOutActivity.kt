package com.example.wavesoffood

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Toast
import com.example.wavesoffood.databinding.ActivityPayOutBinding
import com.example.wavesoffood.model.OrderDetails
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.example.wavesoffood.momo.*   // MomoApi, MomoSign, MomoQrBottomSheet
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import android.content.Intent
import android.net.Uri

class PayOutActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var databaseReference: DatabaseReference
    private lateinit var name: String
    private lateinit var address: String
    private lateinit var phone: String
    private lateinit var totalAmount: String
    private lateinit var foodItemName: ArrayList<String>
    private lateinit var foodItemPrice: ArrayList<String>
    private lateinit var foodItemImage: ArrayList<String>
    private lateinit var foodItemDescription: ArrayList<String>
    private lateinit var foodItemIngredient: ArrayList<String>
    private lateinit var foodItemQuantities: ArrayList<Int>
    private lateinit var userId: String

    // MoMo payment state
    private lateinit var momoApi: MomoApi
    private var momoPaid: Boolean = false
    private var currentOrderId: String? = null
    private var currentRequestId: String? = null
    private var pollJob: Job? = null

    private val prefs by lazy { getSharedPreferences("momo_prefs", MODE_PRIVATE) }

    private lateinit var binding: ActivityPayOutBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPayOutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        momoApi = MomoApi.create(BuildConfig.MOMO_ENDPOINT)
        binding.btnPlaceMyOrder.isEnabled = false // khóa nút lúc đầu

        auth = FirebaseAuth.getInstance()
        databaseReference = FirebaseDatabase.getInstance().getReference()

        // set user data
        setUserData()

        // get order data from Intent
        val intent = intent
        foodItemName = intent.getStringArrayListExtra("FoodItemName") as ArrayList<String>
        foodItemPrice = intent.getStringArrayListExtra("FoodItemPrice") as ArrayList<String>
        foodItemImage = intent.getStringArrayListExtra("FoodItemImage") as ArrayList<String>
        foodItemDescription = intent.getStringArrayListExtra("FoodItemDescription") as ArrayList<String>
        foodItemIngredient = intent.getStringArrayListExtra("FoodItemIngredient") as ArrayList<String>
        foodItemQuantities = intent.getIntegerArrayListExtra("FoodItemQuantities") as ArrayList<Int>

        totalAmount = calculateTotalAmount().toString() + "đ"
        binding.edtTotalAmount.setText(totalAmount)
        binding.edtTotalAmount.isEnabled = false

        // Nút quay lại
        binding.btnBack.setOnClickListener { finish() }

        // Nút thanh toán MoMo
        binding.btnPayMomo.setOnClickListener {
            momoPaid = false
            binding.btnPlaceMyOrder.isEnabled = false
            val amountInt = calculateTotalAmount()
            lifecycleScope.launch { createMomoPaymentAndShowQr(amountInt) }
        }

        // Nút đặt hàng
        binding.btnPlaceMyOrder.setOnClickListener {
            name = binding.edtName.text.toString().trim()
            address = binding.edtAddress.text.toString().trim()
            phone = binding.edtPhone.text.toString().trim()

            if (name.isBlank() || address.isBlank() || phone.isBlank()) {
                Toast.makeText(this, "Please Enter All The Details", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!momoPaid) {
                Toast.makeText(this, "Bạn chưa thanh toán MoMo", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            pleaseOrder()
        }

        // Khôi phục đơn chờ nếu có
        restorePendingPayment()
        if (currentOrderId != null && currentRequestId != null && !momoPaid) {
            lifecycleScope.launch {
                val ok = queryPayment()
                if (ok) markPaidAndEnableOrder()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Khi quay lại từ MoMo, kiểm tra lại 1 lần
        if (currentOrderId != null && currentRequestId != null && !momoPaid) {
            lifecycleScope.launch {
                val ok = queryPayment()
                if (ok) markPaidAndEnableOrder()
            }
        }
    }

    override fun onDestroy() {
        pollJob?.cancel()
        super.onDestroy()
    }

    // ========== MoMo core logic ==========

    private suspend fun createMomoPaymentAndShowQr(amount: Int) {
        try {
            val partnerCode = BuildConfig.MOMO_PARTNER_CODE
            val accessKey = BuildConfig.MOMO_ACCESS_KEY
            val secretKey = BuildConfig.MOMO_SECRET_KEY

            val orderId = "order_${System.currentTimeMillis()}"
            val requestId = "req_${System.currentTimeMillis()}"
            val orderInfo = "Thanh toan don hang WavesOfFood #$orderId"
            val redirectUrl = BuildConfig.MOMO_REDIRECT_URL
            val ipnUrl = BuildConfig.MOMO_IPN_URL
            val extraData = ""

            val rawSignature = "accessKey=$accessKey" +
                    "&amount=$amount" +
                    "&extraData=$extraData" +
                    "&ipnUrl=$ipnUrl" +
                    "&orderId=$orderId" +
                    "&orderInfo=$orderInfo" +
                    "&partnerCode=$partnerCode" +
                    "&redirectUrl=$redirectUrl" +
                    "&requestId=$requestId" +
                    "&requestType=captureWallet"

            val signature = MomoSign.hmacSHA256(rawSignature, secretKey)

            val body = MomoCreateRequest(
                partnerCode = partnerCode,
                partnerName = "WavesOfFood",
                storeId = null,
                requestId = requestId,
                amount = amount.toString(),
                orderId = orderId,
                orderInfo = orderInfo,
                redirectUrl = redirectUrl,
                ipnUrl = ipnUrl,
                extraData = extraData,
                requestType = "captureWallet",
                signature = signature
            )

            val resp = momoApi.create(body)
            android.util.Log.d("MoMoCreate", "resultCode=${resp.resultCode}, message=${resp.message}, deeplink=${resp.deeplink}, payUrl=${resp.payUrl}, qrCodeUrl=${resp.qrCodeUrl}")

            if (resp.resultCode == 0) {
                currentOrderId = orderId
                currentRequestId = requestId
                savePendingPayment(orderId, requestId)

                val opened = tryOpenDeeplinkOrPayUrl(resp.deeplink, resp.payUrl)
                if (!opened && !resp.qrCodeUrl.isNullOrBlank()) {
                } else if (!opened && resp.qrCodeUrl.isNullOrBlank()) {
                    Toast.makeText(this, "Tạo giao dịch MoMo thành công nhưng không có deeplink/payUrl/QR để thanh toán.", Toast.LENGTH_LONG).show()
                }

                pollPaymentUntilSuccess()
            } else {
                Toast.makeText(this, "MoMo create lỗi: code=${resp.resultCode}, msg=${resp.message}", Toast.LENGTH_LONG).show()
            }

        } catch (e: Exception) {
            Toast.makeText(this, "MoMo error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun tryOpenDeeplinkOrPayUrl(deeplink: String?, payUrl: String?): Boolean {
        if (!deeplink.isNullOrBlank()) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deeplink))
                startActivity(intent)
                return true
            } catch (_: Exception) {}
        }
        if (!payUrl.isNullOrBlank()) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(payUrl))
                startActivity(intent)
                return true
            } catch (_: Exception) {}
        }
        return false
    }


    private fun pollPaymentUntilSuccess() {
        pollJob?.cancel()
        pollJob = lifecycleScope.launch {
            repeat(30) { // 90 giây
                val ok = queryPayment()
                if (ok) {
                    markPaidAndEnableOrder()
                    return@launch
                }
                delay(3000)
            }
            if (!momoPaid) {
                Toast.makeText(this@PayOutActivity, "Chưa nhận được thanh toán MoMo. Thử lại.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private suspend fun queryPayment(): Boolean {
        val partnerCode = BuildConfig.MOMO_PARTNER_CODE
        val accessKey = BuildConfig.MOMO_ACCESS_KEY
        val secretKey = BuildConfig.MOMO_SECRET_KEY
        val orderId = currentOrderId ?: return false
        val requestId = currentRequestId ?: return false

        val raw = "accessKey=$accessKey&orderId=$orderId&partnerCode=$partnerCode&requestId=$requestId"
        val sig = MomoSign.hmacSHA256(raw, secretKey)

        val body = MomoQueryRequest(
            partnerCode = partnerCode,
            requestId = requestId,
            orderId = orderId,
            lang = "vi",
            signature = sig
        )

        val resp = momoApi.query(body)
        android.util.Log.d("MoMoQuery", "resultCode=${resp.resultCode}, msg=${resp.message}")
        return resp.resultCode == 0
    }

    // ========== Trạng thái thanh toán ==========
    private fun markPaidAndEnableOrder() {
        momoPaid = true
        binding.btnPlaceMyOrder.isEnabled = true
        Toast.makeText(this, "Thanh toán MoMo thành công. Bạn có thể đặt hàng.", Toast.LENGTH_LONG).show()
        clearPendingPayment()
    }

    private fun savePendingPayment(orderId: String, requestId: String) {
        prefs.edit().putString("orderId", orderId)
            .putString("requestId", requestId)
            .apply()
    }

    private fun clearPendingPayment() {
        prefs.edit().remove("orderId").remove("requestId").apply()
    }

    private fun restorePendingPayment() {
        currentOrderId = prefs.getString("orderId", null)
        currentRequestId = prefs.getString("requestId", null)
    }

    // ========== Firebase & UI logic ==========
    private fun pleaseOrder() {
        userId = auth.currentUser?.uid ?: ""
        val time = System.currentTimeMillis()
        val itemPushKey = databaseReference.child("OrderDetails").push().key
        val orderDetails = OrderDetails(
            userId,
            name,
            foodItemName,
            foodItemPrice,
            foodItemImage,
            foodItemQuantities,
            address,
            totalAmount,
            phone,
            time,
            itemPushKey,
            false,
            false
        )
        val orderReference = databaseReference.child("OrderDetails").child(itemPushKey!!)
        orderReference.setValue(orderDetails).addOnSuccessListener {
            val bottomSheetDialog = CongratsBottomSheet()
            bottomSheetDialog.show(supportFragmentManager, "test")
            removeItemFromCart()
            addOrderToHistory(orderDetails)
        }.addOnFailureListener {
            Toast.makeText(this, "Failed To Order", Toast.LENGTH_SHORT).show()
        }
    }

    private fun addOrderToHistory(orderDetails: OrderDetails) {
        databaseReference.child("users").child(userId).child("BuyHistory")
            .child(orderDetails.itemPushKey!!)
            .setValue(orderDetails)
    }

    private fun removeItemFromCart() {
        val cartItemReference = databaseReference.child("users").child(userId).child("CartItems")
        cartItemReference.removeValue()
    }

    private fun calculateTotalAmount(): Int {
        var total = 0
        for (i in 0 until foodItemPrice.size) {
            val priceStr = foodItemPrice[i]
            val price = priceStr.filter { it.isDigit() }.toIntOrNull() ?: 0
            val quantity = foodItemQuantities[i]
            total += price * quantity
        }
        return total
    }

    private fun setUserData() {
        val user = auth.currentUser ?: return
        val userRef = databaseReference.child("users").child(user.uid)
        userRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    val name = snapshot.child("name").getValue(String::class.java) ?: ""
                    val address = snapshot.child("address").getValue(String::class.java) ?: ""
                    val phone = snapshot.child("phone").getValue(String::class.java) ?: ""
                    binding.edtName.setText(name)
                    binding.edtAddress.setText(address)
                    binding.edtPhone.setText(phone)
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        })
    }
}