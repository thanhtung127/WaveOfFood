package com.example.wavesoffood.adapter

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.wavesoffood.databinding.BuyAgainItemBinding
import java.text.NumberFormat
import java.util.Locale

class BuyAgainAdapter(
    private val buyAgainFoodName: MutableList<String>,
    private val buyAgainFoodPrice:MutableList<String>,
    private val buyAgainFoodImage:MutableList<String>,
    private val requireContext: android.content.Context
): RecyclerView.Adapter<BuyAgainAdapter.BuyAgainViewHolder>() {
    // Formatter dùng lại nhiều lần
    private val vndFormatter: NumberFormat = NumberFormat.getCurrencyInstance(Locale("vi", "VN")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    override fun onBindViewHolder(holder: BuyAgainViewHolder, position: Int) {
        holder.bind(buyAgainFoodName[position],buyAgainFoodPrice[position],buyAgainFoodImage[position])

    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BuyAgainViewHolder {
        val binding = BuyAgainItemBinding.inflate(LayoutInflater.from(parent.context),parent,false)
        return BuyAgainViewHolder(binding)
    }

    override fun getItemCount(): Int {
        return buyAgainFoodName.size
    }

    inner class BuyAgainViewHolder(private val binding: BuyAgainItemBinding): RecyclerView.ViewHolder(binding.root) {
        fun bind(foodName: String, foodPrice: String, foodImage: String) {
            binding.txtBuyAgainFoodName.text = foodName
            binding.txtBuyAgainFoodPrice.text = formatVND(foodPrice)
            val uriString = foodImage
            val  uri = Uri.parse(uriString)
            Glide.with(requireContext).load(uri).into(binding.imgBuyAgainFood)
        }

        private fun formatVND(raw: String?): String {
            val clean = raw?.replace(Regex("[^\\d]"), "") ?: "0"
            val value = clean.toLongOrNull() ?: 0L
            return vndFormatter.format(value)
        }
    }

}