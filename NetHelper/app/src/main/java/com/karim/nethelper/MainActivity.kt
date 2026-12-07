package com.karim.nethelper

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import java.net.Inet4Address
import java.net.NetworkInterface

class MainActivity : Activity() {

    private lateinit var ipText: TextView
    private lateinit var routerInput: EditText
    private var currentIp: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        ipText = findViewById(R.id.ipText)
        routerInput = findViewById(R.id.routerInput)

        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        routerInput.setText(prefs.getString(KEY_ROUTER, DEFAULT_ROUTER))

        findViewById<Button>(R.id.copyButton).setOnClickListener { copyIp() }
        findViewById<Button>(R.id.refreshButton).setOnClickListener { updateIp() }
        findViewById<Button>(R.id.openRouterButton).setOnClickListener { openRouter() }
    }

    override fun onResume() {
        super.onResume()
        updateIp()
    }

    private fun updateIp() {
        val ip = wifiIp()
        if (ip == null) {
            currentIp = ""
            ipText.text = getString(R.string.ip_none)
        } else {
            currentIp = ip
            ipText.text = ip
        }
    }

    private fun copyIp() {
        if (currentIp.isEmpty()) {
            toast(getString(R.string.ip_none))
            return
        }
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("IP", currentIp))
        toast(getString(R.string.copied))
    }

    private fun openRouter() {
        var address = routerInput.text.toString().trim()
        if (address.isEmpty()) {
            address = DEFAULT_ROUTER
        }
        if (!address.startsWith("http://") && !address.startsWith("https://")) {
            address = "http://" + address
        }
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ROUTER, address)
            .apply()
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
        } catch (e: Exception) {
            toast(getString(R.string.no_browser))
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun wifiIp(): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val network = manager.activeNetwork
                if (network != null) {
                    val caps = manager.getNetworkCapabilities(network)
                    val props = manager.getLinkProperties(network)
                    val onWifi = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    if (onWifi && props != null) {
                        for (link in props.linkAddresses) {
                            val address = link.address
                            if (address is Inet4Address &&
                                !address.isLoopbackAddress &&
                                !address.isLinkLocalAddress
                            ) {
                                return address.hostAddress
                            }
                        }
                    }
                }
            } catch (ignored: Exception) {
            }
        }

        // Fallback for older phones: look at the network cards directly.
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val name = nif.name ?: ""
                if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("pdp")) continue
                val addresses = nif.inetAddresses
                while (addresses.hasMoreElements()) {
                    val address = addresses.nextElement()
                    if (address is Inet4Address &&
                        !address.isLoopbackAddress &&
                        address.isSiteLocalAddress
                    ) {
                        return address.hostAddress
                    }
                }
            }
        } catch (ignored: Exception) {
        }
        return null
    }

    companion object {
        private const val PREFS = "nethelper"
        private const val KEY_ROUTER = "router_address"
        private const val DEFAULT_ROUTER = "192.168.1.1"
    }
}
