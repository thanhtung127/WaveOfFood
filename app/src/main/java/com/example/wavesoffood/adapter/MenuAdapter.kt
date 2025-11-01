package com.example.wavesoffood.adapter

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.wavesoffood.DetailsActivity
import com.example.wavesoffood.databinding.MenuItemBinding
import com.example.wavesoffood.model.MenuItem
import java.text.NumberFormat
import java.util.Locale


@Suppress("DEPRECATION")
class MenuAdapter(
    private val menuItems: List<MenuItem>,
    private val requiContext: Context
): RecyclerView.Adapter<MenuAdapter.MenuViewHolder>() {
    // Formatter dùng lại nhiều lần
    private val vndFormatter: NumberFormat = NumberFormat.getCurrencyInstance(Locale("vi", "VN")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MenuViewHolder {
        val binding = MenuItemBinding.inflate(LayoutInflater.from(parent.context),parent,false)
        return MenuViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MenuViewHolder, position: Int) {
        holder.bind(position)
    }

    override fun getItemCount(): Int {
        return menuItems.size
    }

    inner class MenuViewHolder(private val binding: MenuItemBinding): RecyclerView.ViewHolder(binding.root) {
        init {
            binding.root.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION){
                    openDetailsActivity(position)
                }
            }
        }

        private fun openDetailsActivity(position: Int) {
            val menuItem = menuItems[position]

            //a intent to open details activity and pass data
            val intent = Intent(requiContext, DetailsActivity::class.java).apply {
                putExtra("MenuItemName", menuItem.foodName)
                putExtra("MenuItemImage", menuItem.foodImage)
                putExtra("MenuItemDescription", menuItem.foodDescription)
                putExtra("MenuItemIngredient", menuItem.foodIngredient)
                putExtra("MenuItemPrice", menuItem.foodPrice)
            }

            //start the details activity
            requiContext.startActivity(intent)
        }

        //set data in to rcv items name,price,img
        fun bind(position: Int) {
            val menuItem = menuItems[position]
            binding.apply {
                menuFoodName.text = menuItem.foodName
                menuPrice.text = formatVND(menuItem.foodPrice)
                var uri = Uri.parse(menuItem.foodImage)
                Glide.with(requiContext).load(uri).into(menuImage)
            }
        }

        private fun formatVND(raw: String?): String {
            val clean = raw?.replace(Regex("[^\\d]"), "") ?: "0"
            val value = clean.toLongOrNull() ?: 0L
            return vndFormatter.format(value)
        }

    }
    interface OnClickListener{
        fun onItemClick(position: Int)
    }
}


