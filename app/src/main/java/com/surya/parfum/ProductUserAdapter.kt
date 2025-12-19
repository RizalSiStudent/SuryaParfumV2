package com.surya.parfum

import android.content.Intent
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.surya.parfum.databinding.ItemProductUserBinding
import java.text.NumberFormat
import java.util.*
import kotlin.collections.minOrNull

// Ubah constructor menjadi 'var' agar list bisa diupdate
class ProductUserAdapter(private var productList: List<Product>) :
    RecyclerView.Adapter<ProductUserAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemProductUserBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemProductUserBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val product = productList[position]

        // --- 1. Hitung Harga untuk Tampilan & Share ---
        var displayPrice = ""
        val sizes = product.availableSizes
        if (sizes.isNotEmpty()) {
            val minSize = sizes.minOrNull() ?: 0
            val minPrice = product.pricePerMl * minSize
            displayPrice = "Mulai dari ${formatCurrency(minPrice)}"
        } else {
            if (product.price > 0) {
                displayPrice = formatCurrency(product.price)
            } else {
                displayPrice = "Stok Kosong"
            }
        }

        // --- 2. Tampilkan Data ke UI ---
        holder.binding.apply {
            tvProductName.text = product.name
            tvProductPrice.text = displayPrice

            // --- TAMPILKAN STOK (BARU) ---
            // Pastikan TextView 'tvProductStock' sudah ada di layout item_product_user.xml
            if (product.stock > 0) {
                tvProductStock.text = "Stok: ${product.stock}"
                // Warna Hijau Tua untuk stok aman
                tvProductStock.setTextColor(Color.parseColor("#388E3C"))
            } else {
                tvProductStock.text = "Stok Habis"
                // Warna Merah untuk stok habis
                tvProductStock.setTextColor(Color.RED)
            }

            Glide.with(holder.itemView.context)
                .load(product.imageUrl)
                .placeholder(R.drawable.ic_image_placeholder)
                .error(R.drawable.ic_image_placeholder)
                .into(ivProductImage)
        }

        // --- 3. Klik Biasa (Buka Detail) ---
        holder.itemView.setOnClickListener {
            openDetail(holder, product)
        }

        // --- 4. CONTEXT MENU (Tekan Lama) ---
        holder.itemView.setOnCreateContextMenuListener { menu, v, menuInfo ->
            // Judul Menu (Nama Produk)
            menu.setHeaderTitle(product.name)

            // Opsi 1: Lihat Detail
            val detailMenu = menu.add(0, 0, 0, "Lihat Detail")
            detailMenu.setOnMenuItemClickListener {
                openDetail(holder, product)
                true
            }

            // Opsi 2: Bagikan Produk
            val shareMenu = menu.add(0, 1, 1, "Bagikan")
            shareMenu.setOnMenuItemClickListener {
                shareProduct(holder, product, displayPrice)
                true
            }
        }
    }

    override fun getItemCount(): Int = productList.size

    fun updateList(newList: List<Product>) {
        productList = newList
        notifyDataSetChanged()
    }

    private fun formatCurrency(amount: Long): String {
        val format = NumberFormat.getCurrencyInstance(Locale("in", "ID"))
        format.maximumFractionDigits = 0
        return format.format(amount)
    }

    // Fungsi bantuan untuk membuka detail
    private fun openDetail(holder: ViewHolder, product: Product) {
        val context = holder.itemView.context
        val intent = Intent(context, ProductDetailActivity::class.java).apply {
            putExtra("PRODUCT_ID", product.id)
        }
        context.startActivity(intent)
    }

    // Fungsi bantuan untuk membagikan produk
    private fun shareProduct(holder: ViewHolder, product: Product, priceString: String) {
        val context = holder.itemView.context
        val shareText = "Cek parfum *${product.name}* ini di Surya Parfum!\n\nHarga: $priceString\n\nAyo beli sekarang!"

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan via"))
    }
}