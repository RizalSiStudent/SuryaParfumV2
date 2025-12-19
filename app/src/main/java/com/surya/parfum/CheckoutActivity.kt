package com.surya.parfum

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.android.gms.location.LocationServices
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.GeoPoint
import com.surya.parfum.databinding.ActivityCheckoutBinding
import java.util.*

class CheckoutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCheckoutBinding
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private var totalAmount: Long = 0
    private val selectedItems = mutableListOf<CartItem>()
    private var customerLocation: GeoPoint? = null

    // Kode Request Permission
    private val LOCATION_PERMISSION_REQ_CODE = 1000
    private val NOTIFICATION_PERMISSION_REQ_CODE = 1001

    // ID Channel Notifikasi
    private val CHANNEL_ID = "order_notifications"

    // === KONFIGURASI TOKO & JARAK ===
    private val TOKO_LATITUDE = -7.827650797282661
    private val TOKO_LONGITUDE = 112.03274612688416
    private val TOKO_LABEL = "Toko Surya Parfum"
    private val MAX_DELIVERY_DISTANCE_METERS = 5000.0 // 5000 Meter = 5 KM

    // === 1. LAUNCHER UNTUK MENERIMA HASIL DARI MapsActivity ===
    private val mapsLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val lat = result.data?.getDoubleExtra("LATITUDE", 0.0)
            val long = result.data?.getDoubleExtra("LONGITUDE", 0.0)

            if (lat != null && long != null && lat != 0.0) {
                // Simpan koordinat yang dipilih dari peta ke variabel utama
                customerLocation = GeoPoint(lat, long)

                // Cari nama alamat dari koordinat tersebut (Reverse Geocoding)
                getAddressFromCoordinates(lat, long)

                // Hitung dan cek jarak (opsional: beri tahu user langsung saat pilih lokasi)
                checkDistanceAndNotify(lat, long)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCheckoutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        createNotificationChannel()
        checkNotificationPermission()

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        totalAmount = intent.getLongExtra("TOTAL_AMOUNT", 0)
        intent.getParcelableArrayListExtra<CartItem>("SELECTED_ITEMS")?.let {
            selectedItems.addAll(it)
        }

        binding.tvTotalAmount.text = "Total: Rp $totalAmount"
        binding.topAppBar.setNavigationOnClickListener { finish() }

        setupListeners()
    }

    private fun setupListeners() {
        binding.rgMetode.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId == R.id.rbAntar) {
                binding.layoutPengiriman.visibility = View.VISIBLE
                binding.btnViewStoreLocation.visibility = View.GONE
            } else {
                binding.layoutPengiriman.visibility = View.GONE
                binding.btnViewStoreLocation.visibility = View.VISIBLE
            }
        }

        // Tombol Lihat Lokasi Toko
        binding.btnViewStoreLocation.setOnClickListener {
            val gmmIntentUri = Uri.parse("geo:0,0?q=$TOKO_LATITUDE,$TOKO_LONGITUDE($TOKO_LABEL)")
            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
            mapIntent.setPackage("com.google.android.apps.maps")

            if (mapIntent.resolveActivity(packageManager) != null) {
                startActivity(mapIntent)
            } else {
                Toast.makeText(this, "Membuka di browser...", Toast.LENGTH_SHORT).show()
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("http://maps.google.com/maps?q=$TOKO_LATITUDE,$TOKO_LONGITUDE"))
                startActivity(webIntent)
            }
        }

        // Tombol Deteksi Lokasi Otomatis (GPS)
        binding.btnGetLocation.setOnClickListener {
            getCurrentLocation()
        }

        // Tombol Buka Peta
        binding.btnPickLocation.setOnClickListener {
            val intent = Intent(this, MapsActivity::class.java)
            mapsLauncher.launch(intent)
        }

        binding.btnPlaceOrder.setOnClickListener {
            placeOrder()
        }
    }

    // Fungsi helper untuk menghitung jarak dan memberi notifikasi ringan (Toast)
    private fun checkDistanceAndNotify(lat: Double, lng: Double) {
        val results = FloatArray(1)
        Location.distanceBetween(TOKO_LATITUDE, TOKO_LONGITUDE, lat, lng, results)
        val distanceInMeters = results[0]

        if (distanceInMeters > MAX_DELIVERY_DISTANCE_METERS) {
            val km = String.format("%.1f", distanceInMeters / 1000)
            Toast.makeText(this, "Perhatian: Lokasi ini berjarak $km km (di luar batas 5km)", Toast.LENGTH_LONG).show()
        } else {
            val km = String.format("%.1f", distanceInMeters / 1000)
            Toast.makeText(this, "Lokasi terjangkau ($km km dari toko)", Toast.LENGTH_SHORT).show()
        }
    }

    // Fungsi bantuan untuk mengubah koordinat jadi teks alamat
    private fun getAddressFromCoordinates(lat: Double, lng: Double) {
        try {
            val geocoder = Geocoder(this, Locale.getDefault())
            // Batas maksimum 1 hasil
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                geocoder.getFromLocation(lat, lng, 1) { addresses ->
                    if (addresses.isNotEmpty()) {
                        val addressLine = addresses[0].getAddressLine(0)
                        runOnUiThread { binding.etAddress.setText(addressLine) }
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(lat, lng, 1)
                if (addresses != null && addresses.isNotEmpty()) {
                    val addressLine = addresses[0].getAddressLine(0)
                    binding.etAddress.setText(addressLine)
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal memuat nama alamat, koordinat tersimpan.", Toast.LENGTH_SHORT).show()
            // Jika gagal mendapatkan nama jalan, kita isi koordinat saja agar user tahu
            binding.etAddress.setText("Koordinat: $lat, $lng")
        }
    }

    private fun getCurrentLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), LOCATION_PERMISSION_REQ_CODE)
            return
        }

        binding.btnGetLocation.isEnabled = false
        binding.btnGetLocation.text = "Mencari..."

        LocationServices.getFusedLocationProviderClient(this).lastLocation
            .addOnSuccessListener { location ->
                binding.btnGetLocation.isEnabled = true
                binding.btnGetLocation.text = "Cek GPS"

                if (location != null) {
                    customerLocation = GeoPoint(location.latitude, location.longitude)
                    getAddressFromCoordinates(location.latitude, location.longitude)
                    checkDistanceAndNotify(location.latitude, location.longitude) // Cek jarak langsung
                } else {
                    Toast.makeText(this, "Gagal mendapatkan lokasi. Pastikan GPS aktif.", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener {
                binding.btnGetLocation.isEnabled = true
                binding.btnGetLocation.text = "Cek GPS"
                Toast.makeText(this, "Error GPS: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // --- FUNGSI NOTIFIKASI ---
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Status Pesanan"
            val descriptionText = "Notifikasi untuk status pesanan parfum"
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_PERMISSION_REQ_CODE)
            }
        }
    }

    private fun showOrderSuccessNotification() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent: PendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground) // Ganti icon jika perlu
            .setContentTitle("Pesanan Berhasil!")
            .setContentText("Pesanan parfum Anda telah diterima.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            try {
                NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), builder.build())
            } catch (e: SecurityException) {
                // Handle exception
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            LOCATION_PERMISSION_REQ_CODE -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    getCurrentLocation()
                } else {
                    Toast.makeText(this, "Izin lokasi ditolak", Toast.LENGTH_SHORT).show()
                }
            }
            NOTIFICATION_PERMISSION_REQ_CODE -> {
                // Handle result notification permission
            }
        }
    }

    // --- LOGIKA PEMESANAN (UTAMA - DIPERBAIKI) ---
    private fun placeOrder() {
        val name = binding.etName.text.toString().trim()
        val address = binding.etAddress.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()

        val fulfillmentMethod = if (binding.rbAmbilDiToko.isChecked) "Ambil di Toko" else "Antar ke Alamat"

        // 1. Validasi Input
        if (name.isEmpty()) {
            Toast.makeText(this, "Nama penerima wajib diisi", Toast.LENGTH_SHORT).show()
            return
        }

        if (fulfillmentMethod == "Antar ke Alamat") {
            if (address.isEmpty() || phone.isEmpty()) {
                Toast.makeText(this, "Alamat dan nomor telepon wajib diisi", Toast.LENGTH_SHORT).show()
                return
            }

            if (customerLocation == null) {
                Toast.makeText(this, "Mohon gunakan tombol 'Cek GPS' atau 'Pilih di Peta' untuk memastikan lokasi akurat.", Toast.LENGTH_LONG).show()
                return
            }

            val results = FloatArray(1)
            Location.distanceBetween(
                TOKO_LATITUDE, TOKO_LONGITUDE,
                customerLocation!!.latitude, customerLocation!!.longitude,
                results
            )
            val distanceInMeters = results[0]

            if (distanceInMeters > MAX_DELIVERY_DISTANCE_METERS) {
                val distanceInKm = String.format("%.2f", distanceInMeters / 1000)
                Toast.makeText(this, "Maaf, jarak terlalu jauh ($distanceInKm km). Max 5 km.", Toast.LENGTH_LONG).show()
                return
            }
        }

        val currentUser = auth.currentUser ?: return

        binding.btnPlaceOrder.isEnabled = false
        binding.btnPlaceOrder.text = "Memvalidasi Stok..."

        // 2. JALANKAN TRANSAKSI
        // PENTING: Firestore Transaction mengharuskan SEMUA READS sebelum SEMUA WRITES.
        db.runTransaction { transaction ->
            // --- Fase 1: BACA semua stok dulu ---
            val productSnapshots = mutableListOf<com.google.firebase.firestore.DocumentSnapshot>()
            for (item in selectedItems) {
                val productRef = db.collection("products").document(item.productId)
                val snapshot = transaction.get(productRef)
                productSnapshots.add(snapshot)
            }

            // --- Fase 2: Validasi & TULIS (Update) ---
            // Karena kita sudah punya semua snapshot, kita tidak perlu baca lagi.
            // Loop ulang item sesuai urutan snapshot.
            for ((index, item) in selectedItems.withIndex()) {
                val snapshot = productSnapshots[index]
                val productRef = snapshot.reference

                val currentStock = snapshot.getLong("stock") ?: 0
                val qtyRequested = item.quantity.toLong()

                if (currentStock < qtyRequested) {
                    throw FirebaseFirestoreException(
                        "Stok tidak cukup untuk produk: ${item.productName} (Sisa: $currentStock)",
                        FirebaseFirestoreException.Code.ABORTED
                    )
                }

                val newStock = currentStock - qtyRequested
                transaction.update(productRef, "stock", newStock)
            }
            // Return null karena kita tidak perlu mengembalikan data
            return@runTransaction null
        }.addOnSuccessListener {
            // 3. JIKA TRANSAKSI SUKSES (Stok Aman & Sudah Terpotong)
            createOrderInFirestore(currentUser.uid, name, address, phone, fulfillmentMethod)
        }.addOnFailureListener { e ->
            // 4. JIKA GAGAL
            binding.btnPlaceOrder.isEnabled = true
            binding.btnPlaceOrder.text = "Pesan Sekarang"

            val errorMessage = if (e.message != null && e.message!!.contains("Stok tidak cukup")) {
                e.message
            } else {
                "Gagal memproses pesanan: ${e.message}"
            }
            Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
        }
    }

    private fun createOrderInFirestore(userId: String, name: String, address: String, phone: String, fulfillmentMethod: String) {
        binding.btnPlaceOrder.text = "Menyimpan Pesanan..."

        val itemsForOrder = mutableListOf<OrderItem>()
        for (cartItem in selectedItems) {
            val item = OrderItem(
                productId = cartItem.productId,
                productName = cartItem.productName,
                selectedSize = cartItem.selectedSize.toLong(),
                quantity = cartItem.quantity.toLong(),
                price = cartItem.price,
                totalPrice = cartItem.totalPrice
            )
            itemsForOrder.add(item)
        }

        val orderData = Order(
            userId = userId,
            customerName = name,
            address = address,
            phone = phone,
            totalAmount = totalAmount,
            items = itemsForOrder,
            orderDate = com.google.firebase.Timestamp.now(),
            status = "Diproses",
            fulfillmentMethod = fulfillmentMethod,
            customerLocation = if (fulfillmentMethod == "Antar ke Alamat") customerLocation else null
        )

        db.collection("orders").add(orderData)
            .addOnSuccessListener {
                clearCart()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Gagal menyimpan data pesanan. Hubungi admin.", Toast.LENGTH_LONG).show()
                binding.btnPlaceOrder.isEnabled = true
                binding.btnPlaceOrder.text = "Coba Lagi"
            }
    }

    private fun clearCart() {
        val batch = db.batch()
        for (item in selectedItems) {
            val docRef = db.collection("carts").document(item.id)
            batch.delete(docRef)
        }

        batch.commit().addOnSuccessListener {
            showOrderSuccessNotification()
            Toast.makeText(this, "Pesanan berhasil dibuat!", Toast.LENGTH_LONG).show()
            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }.addOnFailureListener {
            Toast.makeText(this, "Gagal mengosongkan keranjang", Toast.LENGTH_SHORT).show()
        }
    }
}