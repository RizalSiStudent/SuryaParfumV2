package com.surya.parfum

import android.view.ContextMenu
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.surya.parfum.databinding.ItemCartBinding

class CartAdapter(
    private val cartItems: MutableList<CartItem>,
    private val onSelectionChanged: () -> Unit,
    private val onDeleteClick: (CartItem) -> Unit
) : RecyclerView.Adapter<CartAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemCartBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCartBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = cartItems[position]
        holder.binding.apply {
            tvProductName.text = item.productName
            tvProductSize.text = "Ukuran: ${item.selectedSize} ml"
            tvProductPrice.text = "Rp ${item.totalPrice}"

            Glide.with(holder.itemView.context)
                .load(item.imageUrl)
                .placeholder(R.drawable.ic_image_placeholder)
                .error(R.drawable.ic_image_placeholder)
                .into(ivProductImage)

            // Atur status checkbox
            cbSelectItem.setOnCheckedChangeListener(null)
            cbSelectItem.isChecked = item.isSelected

            cbSelectItem.setOnCheckedChangeListener { _, isChecked ->
                item.isSelected = isChecked
                onSelectionChanged()
            }

            ivDeleteItem.setOnClickListener {
                onDeleteClick(item)
            }

            // === IMPLEMENTASI CONTEXT MENU (BARU) ===
            // Fungsi ini akan dipanggil saat user melakukan Long Press (Tekan Lama) pada item
            root.setOnCreateContextMenuListener { menu, v, menuInfo ->
                menu.setHeaderTitle("Pilih Aksi") // Judul Menu

                // Menambahkan item menu: groupId, itemId, order, title
                val deleteMenu = menu.add(0, 0, 0, "Hapus Item")

                // Menangani klik pada menu "Hapus Item"
                deleteMenu.setOnMenuItemClickListener {
                    onDeleteClick(item) // Memanggil fungsi hapus yang sama dengan tombol tong sampah
                    true
                }
            }
        }
    }

    override fun getItemCount(): Int = cartItems.size
}