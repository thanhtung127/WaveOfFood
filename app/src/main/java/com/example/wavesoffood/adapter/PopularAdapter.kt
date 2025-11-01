package com.example.wavesoffood.adapter

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.wavesoffood.DetailsActivity
import com.example.wavesoffood.databinding.PopularItemBinding
import java.text.NumberFormat
import java.util.Locale

class PopularAdapter (
    private val items:List<String>,
    private val prices:List<String>,
    private val images:List<Int>,
    private val requiContext:Context
): RecyclerView.Adapter<PopularAdapter.PopularViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PopularViewHolder {
        return PopularViewHolder(PopularItemBinding.inflate(LayoutInflater.from(parent.context),parent,false))
    }

    override fun onBindViewHolder(holder: PopularViewHolder, position: Int) {
        val item = items[position]
        val image = images[position]
        val price = prices[position]
        holder.bind(item,image,price)

        holder.itemView.setOnClickListener {
            // setonclick listener to open details
            val intent = Intent(requiContext, DetailsActivity::class.java)
            intent.putExtra("MenuItemName",item)
            intent.putExtra("MenuItemImage",image)
            requiContext.startActivity(intent)
        }
    }

    override fun getItemCount(): Int {
        return items.size
    }

    class PopularViewHolder(private val binding:PopularItemBinding): RecyclerView.ViewHolder(binding.root) {
        // Formatter dùng lại nhiều lần
        private val vndFormatter: NumberFormat = NumberFormat.getCurrencyInstance(Locale("vi", "VN")).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        private val imagesView = binding.imageView6
        fun bind(item: String, image: Int, price: String) {
            binding.foodNamePopular.text = item
            binding.pricePopular.text = formatVND(price)
            imagesView.setImageResource(image)
        }

        private fun formatVND(raw: String?): String {
            val clean = raw?.replace(Regex("[^\\d]"), "") ?: "0"
            val value = clean.toLongOrNull() ?: 0L
            return vndFormatter.format(value)
        }
    }
}