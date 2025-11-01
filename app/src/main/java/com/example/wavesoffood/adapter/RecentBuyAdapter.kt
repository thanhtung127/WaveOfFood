package com.example.wavesoffood.adapter

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.wavesoffood.databinding.RecentBuyItemBinding
import java.text.NumberFormat
import java.util.Locale

class RecentBuyAdapter(
    private var context: android.content.Context,
    private var foodNameList: ArrayList<String>,
    private var foodImageList: ArrayList<String>,
    private var foodPriceList: ArrayList<String>,
    private var foodQuantityList: ArrayList<Int>
): RecyclerView.Adapter<RecentBuyAdapter.RecentViewHolder>() {
    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): RecentViewHolder {
        val binding = RecentBuyItemBinding.inflate(LayoutInflater.from(parent.context),parent,false)
        return RecentViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: RecentViewHolder,
        position: Int
    ) {
        holder.bind(position)
    }

    override fun getItemCount(): Int {
        return foodNameList.size
    }

     inner class RecentViewHolder(private val binding: RecentBuyItemBinding): RecyclerView.ViewHolder(binding.root){
         // Formatter dùng lại nhiều lần
         private val vndFormatter: NumberFormat = NumberFormat.getCurrencyInstance(Locale("vi", "VN")).apply {
             maximumFractionDigits = 0
             minimumFractionDigits = 0
         }
         fun bind(position: Int) {
             binding.apply {
                 txtfoodName.text = foodNameList[position]
                 txtFoodPrice.text = formatVND(foodPriceList[position])
                 txtFoodQuantity.text = foodQuantityList[position].toString()
                 val uriString = foodImageList[position]
                 val uri = Uri.parse(uriString)
                 Glide.with(context).load(uri).into(imgFood)
             }
         }

         private fun formatVND(raw: String?): String {
             val clean = raw?.replace(Regex("[^\\d]"), "") ?: "0"
             val value = clean.toLongOrNull() ?: 0L
             return vndFormatter.format(value)
         }

     }
}