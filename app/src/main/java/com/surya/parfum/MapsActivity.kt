package com.surya.parfum

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.preference.PreferenceManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.surya.parfum.databinding.ActivityMapsBinding
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

class MapsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMapsBinding
    private var selectedLocation: GeoPoint? = null
    private var locationMarker: Marker? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. PENTING: Konfigurasi User Agent untuk OSM
        // Tanpa ini, peta mungkin tidak akan dimuat (diblokir server OSM)
        Configuration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this))
        Configuration.getInstance().userAgentValue = packageName

        binding = ActivityMapsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupMap()
        setupListeners()
        checkLocationPermission()
    }

    private fun setupMap() {
        binding.mapView.setTileSource(TileSourceFactory.MAPNIK) // Style Peta Standar
        binding.mapView.setMultiTouchControls(true) // Bisa pinch-to-zoom
        binding.mapView.controller.setZoom(15.0)

        // Default ke Indonesia (Jakarta) jika lokasi belum didapat
        val startPoint = GeoPoint(-6.200000, 106.816666)
        binding.mapView.controller.setCenter(startPoint)

        // Sembunyikan tombol zoom bawaan yang jelek
        binding.mapView.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
    }

    private fun setupListeners() {
        // Listener untuk sentuhan di peta (Tap)
        val mapEventsReceiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                p?.let { updateMarker(it) }
                return true
            }

            override fun longPressHelper(p: GeoPoint?): Boolean {
                return false
            }
        }
        val eventsOverlay = MapEventsOverlay(mapEventsReceiver)
        binding.mapView.overlays.add(eventsOverlay)

        // Tombol Konfirmasi
        binding.btnConfirmLocation.setOnClickListener {
            selectedLocation?.let { loc ->
                val resultIntent = Intent()
                resultIntent.putExtra("LATITUDE", loc.latitude)
                resultIntent.putExtra("LONGITUDE", loc.longitude)
                setResult(RESULT_OK, resultIntent)
                finish()
            }
        }

        // Tombol Lokasi Saya
        binding.fabMyLocation.setOnClickListener {
            checkLocationPermission()
        }
    }

    private fun updateMarker(geoPoint: GeoPoint) {
        selectedLocation = geoPoint

        // Hapus marker lama jika ada
        if (locationMarker != null) {
            binding.mapView.overlays.remove(locationMarker)
        }

        // Buat marker baru
        locationMarker = Marker(binding.mapView)
        locationMarker?.position = geoPoint
        locationMarker?.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        locationMarker?.title = "Lokasi Pilihan"

        binding.mapView.overlays.add(locationMarker)
        binding.mapView.invalidate() // Refresh peta

        // Update Text & Aktifkan Tombol
        binding.tvLatLong.text = "${geoPoint.latitude}, ${geoPoint.longitude}"
        binding.btnConfirmLocation.isEnabled = true
    }

    // === PERMISSION HANDLING ===
    private fun checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            enableMyLocation()
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                REQUEST_PERMISSIONS_REQUEST_CODE
            )
        }
    }

    private fun enableMyLocation() {
        val locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(this), binding.mapView)
        locationOverlay.enableMyLocation()
        locationOverlay.enableFollowLocation()
        binding.mapView.overlays.add(locationOverlay)
        binding.mapView.controller.animateTo(locationOverlay.myLocation)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_PERMISSIONS_REQUEST_CODE && grantResults.isNotEmpty()) {
            if (grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableMyLocation()
            } else {
                Toast.makeText(this, "Izin lokasi diperlukan untuk fitur ini", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
    }

    companion object {
        private const val REQUEST_PERMISSIONS_REQUEST_CODE = 1
    }
}