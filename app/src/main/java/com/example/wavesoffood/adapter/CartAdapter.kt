package com.example.wavesoffood.adapter

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.wavesoffood.databinding.CartItemBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import java.text.NumberFormat
import java.util.Locale


@Suppress("DEPRECATION")
class CartAdapter(
    private val context: Context,
    private val cartItems: MutableList<String>,
    private val cartItemPrices: MutableList<String>,
    private val cartDescription: MutableList<String>,
    private val cartImages: MutableList<String>,
    private val cartQuantity: MutableList<Int>,
    private val cartIngredient: MutableList<String>,
    private val cartKeys: MutableList<String>
) : RecyclerView.Adapter<CartAdapter.CartViewHolder>() {
    // Formatter dùng lại nhiều lần
    private val vndFormatter: NumberFormat = NumberFormat.getCurrencyInstance(Locale("vi", "VN")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    private val auth = FirebaseAuth.getInstance()

    companion object {
        private var itemQuantities: IntArray = intArrayOf()
        private lateinit var cartItemReference: DatabaseReference
    }

    init {
        val database = FirebaseDatabase.getInstance(
            "https://waves-of-food-d1318-default-rtdb.asia-southeast1.firebasedatabase.app/"
        )
        val userId = auth.currentUser?.uid ?: ""
        cartItemReference = database.reference
            .child("users") // <-- users
            .child(userId)
            .child("CartItems")

        // khởi tạo từ cartQuantity
        itemQuantities = cartQuantity.toIntArray()

        // nếu thiếu so với cartItems, pad thêm "1"
        if (itemQuantities.size < cartItems.size) {
            val diff = cartItems.size - itemQuantities.size
            itemQuantities += IntArray(diff) { 1 }
            while (cartQuantity.size < cartItems.size) cartQuantity.add(1)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CartViewHolder {
        val binding = CartItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return CartViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CartViewHolder, position: Int) {
        holder.bind(position)
    }

    override fun getItemCount(): Int = cartItems.size

    fun getUpdatedItemsQuantities(): MutableList<Int> = cartQuantity.toMutableList()

    inner class CartViewHolder(private val binding: CartItemBinding) :
        RecyclerView.ViewHolder(binding.root) {

        @SuppressLint("UseKtx")
        fun bind(position: Int) {
            if (position < 0 || position >= cartItems.size || position >= itemQuantities.size) return

            binding.apply {
                val quantity = itemQuantities[position]
                txtCardFoodName.text = cartItems[position]
                txtCardItemPrice.text = formatVND(cartItemPrices[position])

                val uriString = cartImages[position]
                Log.d("image", "food Url: $uriString")
                Glide.with(context).load(Uri.parse(uriString)).into(imgCart)

                txtSoLuong.text = quantity.toString()

                btnTru.setOnClickListener {
                    val pos = bindingAdapterPosition
                    if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
                    giamSoLuong(pos)
                }

                btnCong.setOnClickListener {
                    val pos = bindingAdapterPosition
                    if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
                    tangSoLuong(pos)
                }

                btnDelete.setOnClickListener {
                    val pos = bindingAdapterPosition
                    if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
                    xoaItem(pos)
                }
            }
        }

        private fun formatVND(raw: String?): String {
            val clean = raw?.replace(Regex("[^\\d]"), "") ?: "0"
            val value = clean.toLongOrNull() ?: 0L
            return vndFormatter.format(value)
        }

        private fun giamSoLuong(position: Int) {
            if (position < 0 || position >= itemQuantities.size) return
            if (itemQuantities[position] > 1) {
                itemQuantities[position]--
                cartQuantity[position] = itemQuantities[position]
                binding.txtSoLuong.text = itemQuantities[position].toString()
            }
        }

        private fun tangSoLuong(position: Int) {
            if (position < 0 || position >= itemQuantities.size) return
            if (itemQuantities[position] < 10) {
                itemQuantities[position]++
                cartQuantity[position] = itemQuantities[position]
                binding.txtSoLuong.text = itemQuantities[position].toString()
            }
        }

        private fun xoaItem(position: Int) {
            if (position < 0 ||
                position >= cartKeys.size ||
                position >= cartItems.size ||
                position >= cartQuantity.size
            ) return

            val key = cartKeys[position]
            cartItemReference.child(key).removeValue()
                .addOnSuccessListener {
                    // xoá đồng bộ tất cả list
                    cartItems.removeAt(position)
                    cartImages.removeAt(position)
                    cartDescription.removeAt(position)
                    cartItemPrices.removeAt(position)
                    cartQuantity.removeAt(position)
                    cartIngredient.removeAt(position)
                    cartKeys.removeAt(position)

                    // cập nhật itemQuantities
                    itemQuantities = itemQuantities
                        .filterIndexed { index, _ -> index != position }
                        .toIntArray()

                    Toast.makeText(context, "Item deleted", Toast.LENGTH_SHORT).show()
                    notifyItemRemoved(position)
                    notifyItemRangeChanged(position, itemCount - position)
                }
                .addOnFailureListener {
                    Toast.makeText(context, "Failed to delete", Toast.LENGTH_SHORT).show()
                }
        }
    }
}
