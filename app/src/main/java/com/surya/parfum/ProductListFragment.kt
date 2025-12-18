package com.surya.parfum

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.google.firebase.firestore.FirebaseFirestore
import com.surya.parfum.databinding.FragmentProductListBinding
import java.util.*

class ProductListFragment : Fragment() {

    private var _binding: FragmentProductListBinding? = null
    private val binding get() = _binding!!
    private val TAG = "ProductListDebug"

    private lateinit var db: FirebaseFirestore
    private lateinit var productAdapter: ProductUserAdapter
    private lateinit var sqliteHelper: SearchHistoryDbHelper
    private lateinit var historyAdapter: ArrayAdapter<String>

    private val allProducts = mutableListOf<Product>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProductListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        db = FirebaseFirestore.getInstance()
        sqliteHelper = SearchHistoryDbHelper(requireContext())

        setupRecyclerView()
        setupHistoryListView() // Setup Adapter ListView
        setupSearch()          // Setup Search dengan Listener Fokus Khusus
        fetchProducts()

        // (Opsional) Tampilkan riwayat di Logcat saat aplikasi dibuka
        showHistoryLog()
    }

    private fun setupRecyclerView() {
        productAdapter = ProductUserAdapter(mutableListOf())
        binding.rvUserProducts.apply {
            layoutManager = GridLayoutManager(context, 2)
            adapter = productAdapter
        }
    }

    // === 1. SETUP LIST VIEW RIWAYAT ===
    private fun setupHistoryListView() {
        historyAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, mutableListOf())
        binding.lvSearchHistory.adapter = historyAdapter

        // Saat item riwayat diklik
        binding.lvSearchHistory.setOnItemClickListener { _, _, position, _ ->
            val selectedQuery = historyAdapter.getItem(position)
            if (selectedQuery != null) {
                // Masukkan teks ke search bar & lakukan pencarian
                binding.searchViewUser.setQuery(selectedQuery, true)
                hideHistory()
            }
        }
    }

    // === 2. SETUP SEARCH (DENGAN LOGIKA KLIK INTERNAL) ===
    private fun setupSearch() {
        // A. Ambil EditText internal dari dalam SearchView
        // Ini kuncinya: kita harus pasang listener di EditText-nya langsung, bukan di wrapper SearchView
        val searchEditText = binding.searchViewUser.findViewById<View>(androidx.appcompat.R.id.search_src_text)

        // B. Listener Klik: Agar saat diklik, riwayat muncul
        searchEditText?.setOnClickListener {
            showSearchHistory()
        }

        // C. Listener Fokus: Agar saat pertama kali disentuh, riwayat muncul
        searchEditText?.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                showSearchHistory()
            } else {
                // Beri jeda sedikit sebelum menyembunyikan, supaya klik pada item list sempat terbaca
                binding.lvSearchHistory.postDelayed({ hideHistory() }, 200)
            }
        }

        // D. Listener Standar SearchView (Saat mengetik/enter)
        binding.searchViewUser.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            // Saat tombol "Search" di keyboard ditekan
            override fun onQueryTextSubmit(query: String?): Boolean {
                if (!query.isNullOrEmpty()) {
                    sqliteHelper.addSearchQuery(query)
                    filterProducts(query)
                    hideHistory()
                }
                binding.searchViewUser.clearFocus() // Tutup keyboard
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                if (newText.isNullOrEmpty()) {
                    // Jika teks dihapus habis, tampilkan riwayat lagi
                    showSearchHistory()
                    productAdapter.updateList(allProducts)
                } else {
                    // Jika sedang mengetik, sembunyikan riwayat, tampilkan hasil filter
                    hideHistory()
                    filterProducts(newText)
                }
                return true
            }
        })

        // E. Listener Tombol Close (X)
        val closeBtn = binding.searchViewUser.findViewById<View>(androidx.appcompat.R.id.search_close_btn)
        closeBtn?.setOnClickListener {
            binding.searchViewUser.setQuery("", false)
            binding.searchViewUser.clearFocus()
            showSearchHistory() // Munculkan riwayat saat di-clear
        }
    }

    // === 3. LOGIKA TAMPILKAN/SEMBUNYIKAN ===
    private fun showSearchHistory() {
        val historyList = sqliteHelper.getAllHistory()

        if (historyList.isNotEmpty()) {
            historyAdapter.clear()
            // Tampilkan max 5 riwayat terakhir
            historyAdapter.addAll(historyList.take(5))
            historyAdapter.notifyDataSetChanged()

            binding.lvSearchHistory.visibility = View.VISIBLE
            // Opsional: Sembunyikan produk agar user fokus ke riwayat
            // binding.rvUserProducts.visibility = View.GONE
        } else {
            hideHistory()
        }
    }

    private fun hideHistory() {
        binding.lvSearchHistory.visibility = View.GONE
        binding.rvUserProducts.visibility = View.VISIBLE
    }

    private fun showHistoryLog() {
        val history = sqliteHelper.getAllHistory()
        Log.d("SQLITE_TEST", "Riwayat Pencarian: $history")
    }

    private fun filterProducts(query: String?) {
        if (query != null) {
            val filteredList = ArrayList<Product>()
            val searchQuery = query.lowercase(Locale.getDefault())

            for (product in allProducts) {
                if (product.name.lowercase(Locale.getDefault()).contains(searchQuery)) {
                    filteredList.add(product)
                }
            }

            if (filteredList.isEmpty()) {
                binding.tvEmptySearch.visibility = View.VISIBLE
                binding.rvUserProducts.visibility = View.GONE
            } else {
                binding.tvEmptySearch.visibility = View.GONE
                binding.rvUserProducts.visibility = View.VISIBLE
                productAdapter.updateList(filteredList)
            }
        } else {
            binding.tvEmptySearch.visibility = View.GONE
            binding.rvUserProducts.visibility = View.VISIBLE
            productAdapter.updateList(allProducts)
        }
    }

    private fun fetchProducts() {
        binding.progressBar.visibility = View.VISIBLE
        binding.rvUserProducts.visibility = View.GONE

        db.collection("products")
            .get()
            .addOnSuccessListener { result ->
                binding.progressBar.visibility = View.GONE
                if (!result.isEmpty) {
                    allProducts.clear()
                    for (document in result) {
                        try {
                            val product = document.toObject(Product::class.java)
                            product.id = document.id
                            allProducts.add(product)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error converting document ${document.id}", e)
                        }
                    }
                    productAdapter.updateList(allProducts)
                    binding.rvUserProducts.visibility = View.VISIBLE
                } else {
                    Toast.makeText(context, "Belum ada produk.", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener { exception ->
                binding.progressBar.visibility = View.GONE
                Toast.makeText(context, "Gagal memuat data: ${exception.message}", Toast.LENGTH_LONG).show()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}