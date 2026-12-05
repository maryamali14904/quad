package com.salavat.groundstation

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.ParcelUuid
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import java.util.UUID

class MainActivity : Activity() {
    private val serviceId = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
    private val txId = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")
    private val cccdId = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    private val permissions = if (Build.VERSION.SDK_INT >= 31)
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private var gatt: BluetoothGatt? = null
    private var scanning = false
    private lateinit var status: TextView
    private lateinit var data: TextView
    private lateinit var deviceList: LinearLayout
    private lateinit var scanButton: Button
    private lateinit var connectButton: Button
    private var selected: BluetoothDevice? = null
    private val buffer = StringBuilder()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 17, 31)
        window.navigationBarColor = Color.rgb(9, 17, 31)
        buildUi()
        if (!hasPermissions()) requestPermissions(permissions, 100)
    }

    private fun buildUi() {
        val bg = Color.rgb(9, 17, 31)
        val cyan = Color.rgb(44, 218, 202)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 20)
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val brand = TextView(this).apply {
            text = "SALAVAT\nFLIGHT CONTROL  •  GROUND STATION"
            setTextColor(Color.WHITE); textSize = 25f; typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 8, 0, 22)
        }
        content.addView(brand)
        status = TextView(this).apply {
            text = "●  DISCONNECTED"
            textSize = 14f; setTextColor(Color.rgb(255, 190, 90)); setPadding(0, 10, 0, 18)
        }
        content.addView(status)
        scanButton = button("SCAN FOR SALAVAT", cyan).also { content.addView(it, matchWrap()) }
        scanButton.setOnClickListener { startScan() }
        connectButton = button("DISCONNECT", Color.rgb(70, 90, 115)).also { content.addView(it, matchWrap()) }
        connectButton.visibility = View.GONE
        connectButton.setOnClickListener { disconnect() }

        content.addView(sectionTitle("AVAILABLE DEVICES"))
        deviceList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(deviceList)
        content.addView(sectionTitle("LIVE TELEMETRY"))
        data = TextView(this).apply {
            text = "Waiting for BLE data…"
            textSize = 15f; setTextColor(Color.rgb(205, 220, 235))
            setPadding(16, 18, 16, 18)
            background = rounded(Color.rgb(20, 32, 50), 18)
        }
        content.addView(data, matchWrap())
        val note = TextView(this).apply {
            text = "\nNordic UART • TX notifications\nThis app displays telemetry only. Motor control is intentionally disabled."
            setTextColor(Color.rgb(135, 155, 180)); textSize = 12f
        }
        content.addView(note)
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun sectionTitle(s: String) = TextView(this).apply {
        text = s; setTextColor(Color.rgb(44, 218, 202)); textSize = 12f
        typeface = Typeface.DEFAULT_BOLD; setPadding(0, 24, 0, 10)
    }
    private fun button(label: String, color: Int) = Button(this).apply {
        text = label; isAllCaps = false; setTextColor(Color.rgb(8, 20, 32))
        textSize = 14f; typeface = Typeface.DEFAULT_BOLD
        background = rounded(color, 14)
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius.toFloat()
    }
    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 }

    private fun hasPermissions() = permissions.all {
        checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(requestCode: Int, p: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, p, results)
        if (requestCode == 100 && results.all { it == PackageManager.PERMISSION_GRANTED }) {
            status.text = "●  READY TO SCAN"
        } else status.text = "Bluetooth permission required"
    }

    @SuppressLint("MissingPermission")
    private fun startScan() {
        if (!hasPermissions()) { requestPermissions(permissions, 100); return }
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = manager.adapter
        if (adapter == null || !adapter.isEnabled) {
            status.text = "Turn on Bluetooth, then scan"; return
        }
        scanner = adapter.bluetoothLeScanner
        deviceList.removeAllViews()
        status.text = "●  SCANNING…"
        scanButton.isEnabled = false
        scanning = true
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                val name = result.scanRecord?.deviceName ?: try { device.name } catch (_: Exception) { null }
                if (name.equals("SALAVAT", true) || name.equals("Quadcopter_S3", true)) {
                    runOnUiThread { addDevice(device, name ?: "SALAVAT", result.rssi) }
                }
            }
            override fun onScanFailed(errorCode: Int) {
                runOnUiThread { status.text = "Scan failed: $errorCode"; scanButton.isEnabled = true }
            }
        }
        scanCallback = cb
        scanner?.startScan(cb)
        status.postDelayed({
            if (scanning) {
                stopScan()
                status.text = if (deviceList.childCount > 0) "●  DEVICE FOUND" else "No SALAVAT found — check ESP32 advertising"
            }
        }, 12000)
    }

    @SuppressLint("MissingPermission")
    private fun addDevice(device: BluetoothDevice, name: String, rssi: Int) {
        if ((0 until deviceList.childCount).any {
            (deviceList.getChildAt(it).tag as? String) == device.address
        }) return
        val row = TextView(this).apply {
            text = "$name     ${rssi} dBm\nTap to connect"
            tag = device.address
            textSize = 15f; setTextColor(Color.WHITE); setPadding(16, 14, 16, 14)
            background = rounded(Color.rgb(25, 42, 62), 14)
            setOnClickListener {
                selected = device
                stopScan()
                status.text = "●  CONNECTING TO $name…"
                gatt = device.connectGatt(this@MainActivity, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            }
        }
        deviceList.addView(row, matchWrap())
    }

    @SuppressLint("MissingPermission")
    private fun stopScan() {
        if (scanning) {
            scanCallback?.let { scanner?.stopScan(it) }
            scanning = false
        }
        scanButton.isEnabled = true
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, statusCode: Int, newState: Int) {
            runOnUiThread {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    status.text = "●  CONNECTED — DISCOVERING UART"
                    connectButton.visibility = View.VISIBLE
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    status.text = "●  DISCONNECTED"
                    connectButton.visibility = View.GONE
                    data.text = "Waiting for BLE data…"
                    g.close()
                    if (gatt === g) gatt = null
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, statusCode: Int) {
            val service = g.getService(serviceId)
            val tx = service?.getCharacteristic(txId)
            runOnUiThread {
                if (tx == null) {
                    status.text = "Connected, but Nordic UART TX not found"
                    return@runOnUiThread
                }
                g.setCharacteristicNotification(tx, true)
                val cccd = tx.getDescriptor(cccdId)
                if (cccd != null) {
                    if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    else {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        g.writeDescriptor(cccd)
                    }
                }
                status.text = "●  CONNECTED — RECEIVING TELEMETRY"
            }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (characteristic.uuid == txId) consume(characteristic.value ?: byteArrayOf())
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            if (characteristic.uuid == txId) consume(value)
        }
    }

    private fun consume(bytes: ByteArray) {
        val chunk = String(bytes, Charsets.UTF_8)
        runOnUiThread {
            buffer.append(chunk)
            while (buffer.contains("\n")) {
                val line = buffer.substringBefore("\n").trim()
                buffer.delete(0, buffer.indexOf("\n") + 1)
                if (line.isNotEmpty()) {
                    val fields = line.split(",")
                    data.text = if (fields.size >= 8) {
                        "TIME       ${fields[0]} ms\nACCEL X    ${fields[1]}\nACCEL Y    ${fields[2]}\nACCEL Z    ${fields[3]}\nGYRO X     ${fields[4]}\nGYRO Y     ${fields[5]}\nGYRO Z     ${fields[6]}\nTEMP       ${fields[7]}\n\nRAW\n$line"
                    } else line
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun disconnect() {
        stopScan()
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        status.text = "●  DISCONNECTED"
        connectButton.visibility = View.GONE
    }

    override fun onDestroy() {
        stopScan()
        gatt?.close()
        super.onDestroy()
    }
}
