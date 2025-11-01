package com.example.wavesoffood.Fragment

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.wavesoffood.RecentOrderItems
import com.example.wavesoffood.adapter.BuyAgainAdapter
import com.example.wavesoffood.databinding.FragmentHistoryBinding
import com.example.wavesoffood.model.OrderDetails
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import java.text.NumberFormat
import java.util.Locale

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private lateinit var buyAgainAdapter: BuyAgainAdapter
    private lateinit var database: FirebaseDatabase
    private lateinit var auth: FirebaseAuth
    private lateinit var userId: String
    private var listOfOrderItem: ArrayList<OrderDetails> = arrayListOf()

    private var buyItemReference: DatabaseReference? = null
    private var valueListener: ValueEventListener? = null

    private var paymentRef: DatabaseReference? = null
    private var paymentListener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.recentbuyitem.visibility = View.INVISIBLE

        userId = auth.currentUser?.uid ?: ""
        if (userId.isBlank()) {
            binding.recentbuyitem.visibility = View.INVISIBLE
            return
        }

        binding.recentbuyitem.setOnClickListener { seeItemsRecentBuy() }
        binding.btnReceived.setOnClickListener { updateOrderStatus() }

        retrieveBuyHistory()
    }

    private fun updateOrderStatus() {
        if (listOfOrderItem.isEmpty()) return
        val itemPushKey = listOfOrderItem.first().itemPushKey ?: return

        val completeOrderReference =
            database.reference.child("CompletedOrder").child(itemPushKey)

        // Đánh dấu đã nhận
        completeOrderReference.child("paymentReceived").setValue(true)

        // Đồng bộ sang BuyHistory để UI user ở node này cũng nắm được
        database.reference.child("users").child(userId)
            .child("BuyHistory").child(itemPushKey)
            .child("paymentReceived").setValue(true)

        // Cập nhật UI ngay
        binding.btnReceived.visibility = View.GONE
        binding.orderdStatus.background?.setTint(Color.GREEN)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        valueListener?.let { listener -> buyItemReference?.removeEventListener(listener) }
        paymentListener?.let { listener -> paymentRef?.removeEventListener(listener) }
        valueListener = null
        buyItemReference = null
        paymentListener = null
        paymentRef = null
        _binding = null
    }

    private fun seeItemsRecentBuy() {
        val ctx = context ?: return
        if (listOfOrderItem.isEmpty()) return

        val intent = Intent(ctx, RecentOrderItems::class.java)
        intent.putExtra("RecentBuyOrderItem", listOfOrderItem)
        startActivity(intent)
    }

    private fun retrieveBuyHistory() {
        buyItemReference = database.reference
            .child("users")
            .child(userId)
            .child("BuyHistory")

        val shortingQuery = buyItemReference!!.orderByChild("currentTime")

        valueListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val bindingNow = _binding ?: return

                listOfOrderItem.clear()
                for (buySnapshot in snapshot.children) {
                    val buyHistoryItem = buySnapshot.getValue(OrderDetails::class.java)
                    if (buyHistoryItem != null) listOfOrderItem.add(buyHistoryItem)
                }

                // Mới nhất lên đầu
                listOfOrderItem.reverse()

                if (listOfOrderItem.isNotEmpty()) {
                    setDataInRecentBuyItem()
                    setPreviousBuyItemsRecyclerView()
                } else {
                    bindingNow.recentbuyitem.visibility = View.INVISIBLE
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        shortingQuery.addValueEventListener(valueListener as ValueEventListener)
    }

    private val vndFormatter: NumberFormat = NumberFormat.getCurrencyInstance(Locale("vi", "VN")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    private fun formatVND(raw: String?): String {
        val clean = raw?.replace(Regex("[^\\d]"), "") ?: "0"
        val value = clean.toLongOrNull() ?: 0L
        return vndFormatter.format(value)
    }

    private fun setDataInRecentBuyItem() {
        val b = _binding ?: return

        val recentOrderItem = listOfOrderItem.firstOrNull() ?: run {
            b.recentbuyitem.visibility = View.INVISIBLE
            return
        }

        b.recentbuyitem.visibility = View.VISIBLE

        with(b) {
            txtFoodNameBuyAgain.text = recentOrderItem.foodNames?.firstOrNull().orEmpty()
            txtFoodPriceBuyAgain.text = formatVND(recentOrderItem.foodPrices?.firstOrNull().orEmpty())

            val image = recentOrderItem.foodImages?.firstOrNull().orEmpty()
            if (image.isNotBlank()) {
                val uri = Uri.parse(image)
                Glide.with(b.root).load(uri).into(imgFoodBuyAgain)
            } else {
                imgFoodBuyAgain.setImageDrawable(null)
            }

            // === Trạng thái theo yêu cầu ===
            val isAccepted = recentOrderItem.orderAccepted == true
            val isDispatched = recentOrderItem.dispatched == true
            val isReceived = recentOrderItem.paymentReceived == true

            when {
                // Chưa accepted
                !isAccepted -> {
                    btnReceived.visibility = View.GONE
                    orderdStatus.background?.setTint(Color.GRAY) // Pending
                }
                // Đã accepted nhưng CHƯA dispatch -> KHÔNG hiện nút, xanh dương
                isAccepted && !isDispatched -> {
                    btnReceived.visibility = View.GONE
                    orderdStatus.background?.setTint(Color.parseColor("#2196F3")) // Accepted
                }
                // Đã dispatch nhưng CHƯA received -> HIỆN nút, vẫn xanh dương
                isDispatched && !isReceived -> {
                    btnReceived.visibility = View.VISIBLE
                    orderdStatus.background?.setTint(Color.YELLOW) // Dispatched, chờ nhận
                }
                // Đã received
                else -> {
                    btnReceived.visibility = View.GONE
                    orderdStatus.background?.setTint(Color.GREEN) // Received
                }
            }

            watchPaymentReceivedForLatestOrder(recentOrderItem)
        }
    }

    private fun watchPaymentReceivedForLatestOrder(latest: OrderDetails) {
        val key = latest.itemPushKey ?: return
        paymentRef =
            database.reference.child("CompletedOrder").child(key).child("paymentReceived")

        paymentListener = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) {
                val received = snap.getValue(Boolean::class.java) == true
                if (received) {
                    binding.btnReceived.visibility = View.GONE
                    binding.orderdStatus.background?.setTint(Color.GREEN)
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        paymentRef?.addValueEventListener(paymentListener as ValueEventListener)
    }

    private fun setPreviousBuyItemsRecyclerView() {
        val b = _binding ?: return
        val ctx = context ?: return

        val buyAgainFoodName = mutableListOf<String>()
        val buyAgainFoodPrice = mutableListOf<String>()
        val buyAgainFoodImage = mutableListOf<String>()

        listOfOrderItem.forEach { order ->
            val names = order.foodNames ?: emptyList()
            val prices = order.foodPrices ?: emptyList()
            val images = order.foodImages ?: emptyList()

            val count = minOf(names.size, prices.size, images.size)
            for (i in 0 until count) {
                buyAgainFoodName.add(names[i])
                buyAgainFoodPrice.add(prices[i])
                buyAgainFoodImage.add(images[i])
            }
        }

        b.rcvBuyAgain.layoutManager = LinearLayoutManager(ctx)
        buyAgainAdapter = BuyAgainAdapter(
            buyAgainFoodName,
            buyAgainFoodPrice,
            buyAgainFoodImage,
            ctx
        )
        b.rcvBuyAgain.adapter = buyAgainAdapter
    }
}
