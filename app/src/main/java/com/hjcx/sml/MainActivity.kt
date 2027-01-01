package com.hjcx.sml

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*
import com.google.android.gms.tasks.Task
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.DecimalFormat
import java.util.concurrent.ConcurrentHashMap

class MainActivity : Activity() {
    companion object {
        private const val SERVICE_ID = "com.hjcx.sml.filetransfer"
        private const val REQ_PERMISSIONS = 100
        private const val REQ_PICK_FILES = 101
        private const val REQ_SAVE_FILE = 102
        private const val PREFS = "sml_preferences"
    }

    private val navy = Color.rgb(13, 25, 43)
    private val blue = Color.rgb(35, 112, 224)
    private val cyan = Color.rgb(41, 181, 207)
    private val ink = Color.rgb(28, 42, 60)
    private val muted = Color.rgb(112, 128, 148)
    private val page = Color.rgb(244, 247, 251)
    private val white = Color.WHITE
    private val client by lazy { Nearby.getConnectionsClient(this) }

    private lateinit var root: LinearLayout
    private lateinit var body: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var progressText: TextView
    private lateinit var deviceList: LinearLayout
    private lateinit var transferList: LinearLayout

    private var mode = "home"
    private var connectedEndpoint: String? = null
    private var connectedName: String = ""
    private var isAdvertising = false
    private var isDiscovering = false
    private var pendingUris: List<Uri> = emptyList()
    private var pendingFileIndex = 0
    private val discovered = LinkedHashMap<String, String>()
    private val incomingFiles = ConcurrentHashMap<Long, Payload>()
    private val incomingMetadata = ConcurrentHashMap<Long, JSONObject>()
    private val incomingCompleted = ConcurrentHashMap.newKeySet<Long>()
    private val outgoingPayloads = ConcurrentHashMap<Long, String>()
    private val completedIncoming = LinkedHashMap<String, Uri>()
    private val history = mutableListOf<String>()
    private var currentReceiveName: String? = null
    private var lastProgressBytes = 0L
    private var lastProgressAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadHistory()
        showHome()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopDiscoveryAndAdvertising()
        // Do not force-disconnect an active transfer just because the screen is recreated.
    }

    private fun requiredPermissions(): Array<String> {
        val p = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            p += Manifest.permission.BLUETOOTH_SCAN
            p += Manifest.permission.BLUETOOTH_CONNECT
            p += Manifest.permission.BLUETOOTH_ADVERTISE
        } else {
            p += Manifest.permission.ACCESS_FINE_LOCATION
            if (Build.VERSION.SDK_INT <= 28) p += Manifest.permission.ACCESS_COARSE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= 33) {
            p += Manifest.permission.NEARBY_WIFI_DEVICES
        }
        if (Build.VERSION.SDK_INT <= 32) p += Manifest.permission.READ_EXTERNAL_STORAGE
        if (Build.VERSION.SDK_INT <= 28) p += Manifest.permission.WRITE_EXTERNAL_STORAGE
        return p.distinct().toTypedArray()
    }

    private fun hasPermissions(): Boolean =
        requiredPermissions().all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun ensurePermissions(onGranted: () -> Unit) {
        if (hasPermissions()) onGranted()
        else {
            permissionAction = onGranted
            requestPermissions(requiredPermissions(), REQ_PERMISSIONS)
        }
    }

    private var permissionAction: (() -> Unit)? = null

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERMISSIONS) {
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                permissionAction?.invoke()
            } else {
                toast("Nearby permissions are required to discover and connect to devices.")
            }
            permissionAction = null
        }
    }

    private fun showHome() {
        mode = "home"
        page("Your files, moving freely", "Fast offline sharing between Android devices") {
            val hero = card()
            hero.setBackground(gradient(navy, Color.rgb(25, 54, 87), 24))
            hero.addView(label("SML", 31, white, true))
            hero.addView(label("Simple • Mobile • Local", 13, Color.rgb(190, 216, 241), true))
            hero.addView(space(18))
            hero.addView(label("Share without limits.", 22, white, true))
            hero.addView(label("No ads. No account. Your files go directly to nearby devices.", 13, Color.rgb(218, 230, 242), false))
            body.addView(hero)

            body.addView(section("Start sharing", "Choose what you want to do"))
            val send = featureCard("↑", "Send files", "Choose photos, videos or documents and find a nearby device", blue)
            send.setOnClickListener { ensurePermissions { openPicker() } }
            body.addView(send)
            val receive = featureCard("↓", "Receive files", "Make this phone visible and approve incoming requests", cyan)
            receive.setOnClickListener { ensurePermissions { startReceiving() } }
            body.addView(receive)

            body.addView(section("Connection", "Your current sharing status"))
            val status = card()
            status.addView(rowDot("●", if (connectedEndpoint != null) Color.rgb(26, 164, 106) else muted,
                if (connectedEndpoint != null) "Connected to $connectedName" else "Not connected"))
            status.addView(label(if (connectedEndpoint != null) "Ready to transfer files" else "Start Send or Receive to connect another SML device.", 12, muted, false))
            body.addView(status)

            body.addView(section("Recent transfers", "Latest activity on this device"))
            val historyCard = card()
            if (history.isEmpty()) {
                historyCard.addView(label("No transfers yet", 16, ink, true))
                historyCard.addView(label("Your completed and failed transfers will appear here.", 13, muted, false))
            } else {
                history.take(5).forEach { historyCard.addView(label(it, 13, ink, false).apply { setPadding(0, dp(7), 0, dp(7)) }) }
            }
            body.addView(historyCard)
            body.addView(space(12))
            body.addView(navButton("About SML", "ⓘ") { showAbout() })
        }
    }

    private fun showSendScreen() {
        mode = "send"
        page("Send files", "Select files, then connect to a nearby SML device") {
            body.addView(card().apply {
                addView(label("Selected files", 17, ink, true))
                addView(label(if (pendingUris.isEmpty()) "No files selected yet." else "${pendingUris.size} file(s) selected", 13, muted, false))
            })
            body.addView(primaryButton("Choose files") { ensurePermissions { openPicker() } })
            body.addView(section("Nearby devices", "Keep the receiving phone on its Receive screen"))
            deviceList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            body.addView(deviceList)
            if (discovered.isEmpty()) deviceList.addView(emptyState("No devices found yet", "Tap Scan and make sure the other phone is discoverable."))
            body.addView(primaryButton("Scan for devices") { ensurePermissions { startDiscovery() } })
            body.addView(secondaryButton("Stop scanning") { stopDiscovery(); refreshDeviceList() })
            if (connectedEndpoint != null) {
                body.addView(section("Connected device", connectedName))
                body.addView(primaryButton("Send selected files") { sendNextFile() })
                body.addView(secondaryButton("Disconnect") { disconnect() })
            }
            body.addView(secondaryButton("Back to home") { stopDiscovery(); showHome() })
        }
    }

    private fun showReceiveScreen() {
        mode = "receive"
        page("Receive files", "Make your phone discoverable to nearby SML devices") {
            val status = card()
            status.addView(rowDot("●", if (isAdvertising) Color.rgb(26, 164, 106) else muted,
                if (isAdvertising) "Visible to nearby SML devices" else "Not currently discoverable"))
            status.addView(label("Keep this screen open while waiting for a sender. Incoming connection requests require your approval.", 13, muted, false))
            body.addView(status)
            body.addView(primaryButton(if (isAdvertising) "Stop receiving" else "Make discoverable") {
                ensurePermissions {
                    if (isAdvertising) { stopAdvertising(); showReceiveScreen() }
                    else startAdvertising()
                }
            })
            body.addView(section("Incoming files", "Transfers received during this session"))
            transferList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            body.addView(transferList)
            if (completedIncoming.isEmpty()) transferList.addView(emptyState("Nothing received yet", "When a file arrives, it will appear here."))
            completedIncoming.forEach { (name, uri) ->
                val item = card()
                item.addView(label("✓  $name", 14, ink, true))
                item.addView(secondaryButton("Open file") { openReceived(uri) })
                transferList.addView(item)
            }
            body.addView(secondaryButton("Back to home") { stopAdvertising(); showHome() })
        }
    }

    private fun page(title: String, subtitle: String, content: () -> Unit) {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(page)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(22))
            setBackground(gradient(navy, Color.rgb(24, 52, 82), 0))
        }
        top.addView(label("SML", 27, white, true))
        top.addView(label("by HJCX Technologies", 12, Color.rgb(180, 207, 233), false))
        top.addView(label(title, 22, white, true).apply { setPadding(0, dp(18), 0, dp(4)) })
        top.addView(label(subtitle, 13, Color.rgb(205, 221, 238), false))
        root.addView(top)
        val scroll = ScrollView(this)
        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(17), dp(17), dp(26))
        }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        content()
    }

    private fun startReceiving() {
        mode = "receive"
        showReceiveScreen()
        startAdvertising()
    }

    private fun startAdvertising() {
        if (isAdvertising) return
        val options = AdvertisingOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        client.startAdvertising(deviceName(), SERVICE_ID, lifecycleCallback, options)
            .addOnSuccessListener {
                isAdvertising = true
                showReceiveScreen()
                toast("Your phone is discoverable.")
            }.addOnFailureListener { e -> toast("Could not start receiving: ${e.localizedMessage ?: "Check permissions and Bluetooth/Wi-Fi."}") }
    }

    private fun startDiscovery() {
        if (isDiscovering) return
        discovered.clear()
        refreshDeviceList()
        val options = DiscoveryOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        client.startDiscovery(SERVICE_ID, discoveryCallback, options)
            .addOnSuccessListener {
                isDiscovering = true
                toast("Searching for nearby SML devices…")
            }.addOnFailureListener { e -> toast("Scan failed: ${e.localizedMessage ?: "Check permissions."}") }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            runOnUiThread {
                discovered[endpointId] = info.endpointName
                refreshDeviceList()
            }
        }
        override fun onEndpointLost(endpointId: String) {
            runOnUiThread { discovered.remove(endpointId); refreshDeviceList() }
        }
    }

    private val lifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            connectedName = info.endpointName
            runOnUiThread {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Connection request")
                    .setMessage("${info.endpointName} wants to connect.\n\nVerification code: ${info.authenticationDigits}\n\nOnly accept if the code matches on both devices.")
                    .setPositiveButton("Accept") { _, _ -> client.acceptConnection(endpointId, payloadCallback) }
                    .setNegativeButton("Decline") { _, _ -> client.rejectConnection(endpointId) }
                    .setCancelable(false)
                    .show()
            }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            runOnUiThread {
                if (result.status.statusCode == ConnectionsStatusCodes.STATUS_OK) {
                    connectedEndpoint = endpointId
                    connectedName = discovered[endpointId] ?: connectedName.ifBlank { "Nearby device" }
                    startTransferForegroundService()
                    stopDiscovery()
                    showSendOrReceiveConnected()
                    toast("Secure connection established.")
                } else {
                    toast("Connection was not accepted. Try again.")
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            runOnUiThread {
                if (connectedEndpoint == endpointId) {
                    connectedEndpoint = null
                    connectedName = ""
                    stopTransferForegroundService()
                    toast("Device disconnected.")
                    if (mode == "send") showSendScreen() else if (mode == "receive") showReceiveScreen()
                }
            }
        }
    }

    private fun showSendOrReceiveConnected() {
        if (mode == "send") showSendScreen()
        else if (mode == "receive") showReceiveScreen()
    }

    private fun connect(endpointId: String, name: String) {
        connectedName = name
        client.requestConnection(deviceName(), endpointId, lifecycleCallback)
            .addOnFailureListener { e -> toast("Connection request failed: ${e.localizedMessage}") }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            when (payload.type) {
                Payload.Type.BYTES -> {
                    try {
                        val bytes = payload.asBytes() ?: return
                        val data = JSONObject(String(bytes, Charsets.UTF_8))
                        if (data.optString("kind") == "sml-file-meta") {
                            val id = data.getLong("payloadId")
                            incomingMetadata[id] = data
                            if (incomingCompleted.contains(id)) finishIncoming(id)
                        }
                    } catch (_: Exception) { }
                }
                Payload.Type.FILE -> incomingFiles[payload.id] = payload
                else -> { }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            runOnUiThread {
                if (update.status == PayloadTransferUpdate.Status.IN_PROGRESS) {
                    val total = update.totalBytes
                    val pct = if (total > 0) (update.bytesTransferred * 100 / total).toInt() else 0
                    val now = System.currentTimeMillis()
                    val elapsed = now - lastProgressAt
                    val speed = if (elapsed > 0) ((update.bytesTransferred - lastProgressBytes).coerceAtLeast(0L) * 1000L / elapsed) else 0L
                    lastProgressBytes = update.bytesTransferred
                    lastProgressAt = now
                    if (::progressText.isInitialized) {
                        progressText.text = "$pct% • ${formatBytes(update.bytesTransferred)} / ${formatBytes(total)} • ${formatBytes(speed)}/s"
                    }
                    if (::progressBar.isInitialized) progressBar.progress = pct
                } else if (update.status == PayloadTransferUpdate.Status.SUCCESS) {
                    if (incomingFiles.containsKey(update.payloadId)) {
                        incomingCompleted.add(update.payloadId)
                        finishIncoming(update.payloadId)
                    }
                    val sentName = outgoingPayloads.remove(update.payloadId)
                    if (sentName != null) {
                        addHistory("Sent • $sentName • Complete")
                        toast("Sent $sentName successfully.")
                        pendingFileIndex++
                        sendNextFile()
                    }
                } else if (update.status == PayloadTransferUpdate.Status.FAILURE) {
                    val sentName = outgoingPayloads.remove(update.payloadId)
                    addHistory("Failed • ${sentName ?: "Incoming file"}")
                    toast("Transfer failed. Keep both devices nearby and retry.")
                } else if (update.status == PayloadTransferUpdate.Status.CANCELED) {
                    toast("Transfer canceled.")
                }
            }
        }
    }

    private fun openPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(intent, REQ_PICK_FILES)
    }

    @Deprecated("Legacy activity result used for Android 8 compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        if (requestCode == REQ_PICK_FILES) {
            val uris = mutableListOf<Uri>()
            data.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
            }
            data.data?.let { if (uris.isEmpty()) uris.add(it) }
            if (uris.isNotEmpty()) {
                pendingUris = uris
                pendingFileIndex = 0
                if (mode != "send") showSendScreen() else showSendScreen()
                toast("${uris.size} file(s) selected.")
                if (connectedEndpoint != null) sendNextFile()
            }
        } else if (requestCode == REQ_SAVE_FILE) {
            val source = currentReceiveName
            val uri = data.data
            if (uri != null && source != null) {
                try {
                    val file = File(source)
                    contentResolver.openOutputStream(uri)?.use { out -> FileInputStream(file).use { it.copyTo(out) } }
                    completedIncoming[file.name] = uri
                    addHistory("Received • ${file.name} • Saved")
                    file.delete()
                    if (mode == "receive") showReceiveScreen()
                    toast("File saved successfully.")
                } catch (e: Exception) { toast("Could not save file: ${e.localizedMessage}") }
            }
        }
    }

    private fun sendNextFile() {
        val endpoint = connectedEndpoint ?: run { toast("Connect to a nearby device first."); return }
        if (pendingUris.isEmpty()) { toast("Choose files first."); return }
        if (pendingFileIndex >= pendingUris.size) {
            toast("All selected files have been sent.")
            pendingUris = emptyList()
            pendingFileIndex = 0
            showSendScreen()
            return
        }
        val uri = pendingUris[pendingFileIndex]
        try {
            val name = displayName(uri)
            val temp = File(cacheDir, "send_${System.currentTimeMillis()}_${safeName(name)}")
            contentResolver.openInputStream(uri)?.use { input -> FileOutputStream(temp).use { output -> input.copyTo(output) } }
                ?: throw IllegalStateException("Unable to read selected file.")
            val filePayload = Payload.fromFile(temp)
            val meta = JSONObject().apply {
                put("kind", "sml-file-meta")
                put("payloadId", filePayload.id)
                put("name", name)
                put("sha256", sha256(temp))
            }
            outgoingPayloads[filePayload.id] = name
            client.sendPayload(endpoint, Payload.fromBytes(meta.toString().toByteArray(Charsets.UTF_8)))
                .addOnFailureListener { e -> runOnUiThread { toast("Could not send file details: ${e.localizedMessage}") } }
            client.sendPayload(endpoint, filePayload)
                .addOnSuccessListener { runOnUiThread { showTransferScreen(name, "Sending to $connectedName") } }
                .addOnFailureListener { e ->
                    runOnUiThread {
                        outgoingPayloads.remove(filePayload.id)
                        toast("Could not start transfer: ${e.localizedMessage}")
                    }
                }
        } catch (e: Exception) {
            toast("Unable to prepare file: ${e.localizedMessage}")
        }
    }

    private fun showTransferScreen(name: String, subtitle: String) {
        mode = "transfer"
        lastProgressBytes = 0L
        lastProgressAt = System.currentTimeMillis()
        page("Transferring file", subtitle) {
            val c = card()
            c.addView(label("⇧", 32, blue, true).apply { gravity = Gravity.CENTER })
            c.addView(label(name, 17, ink, true).apply { gravity = Gravity.CENTER })
            c.addView(space(12))
            progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = 0
            }
            c.addView(progressBar, LinearLayout.LayoutParams(-1, dp(8)))
            progressText = label("Preparing transfer…", 13, muted, false).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0) }
            c.addView(progressText)
            body.addView(c)
            body.addView(secondaryButton("Back to home") { showHome() })
        }
    }


    private fun finishIncoming(payloadId: Long) {
        val filePayload = incomingFiles.remove(payloadId) ?: return
        val meta = incomingMetadata.remove(payloadId) ?: run {
            incomingFiles[payloadId] = filePayload
            return
        }
        if (!incomingCompleted.remove(payloadId)) {
            incomingFiles[payloadId] = filePayload
            incomingMetadata[payloadId] = meta
            return
        }
        val name = safeName(meta.optString("name", "SML-$payloadId.bin"))
        Thread({
            try {
                val receivedFile = filePayload.asFile()
                    ?: throw IllegalStateException("Received file payload is unavailable.")
                val sourceUri = receivedFile.asUri()
                    ?: throw IllegalStateException("Received file URI is unavailable.")
                val temp = File(cacheDir, "verify_$payloadId")
                contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(temp).use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Received file is unavailable.")
                filePayload.close()
                val expected = meta.optString("sha256")
                val actual = sha256(temp)
                if (expected.isBlank() || !expected.equals(actual, ignoreCase = true)) {
                    temp.delete()
                    runOnUiThread { toast("File integrity check failed. The received file was discarded.") }
                    return@Thread
                }
                currentReceiveName = temp.absolutePath
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("File received and verified")
                        .setMessage("$name passed its SHA-256 integrity check. Save it to Downloads?")
                        .setPositiveButton("Save to Downloads") { _, _ -> saveToDownloads(temp, name) }
                        .setNegativeButton("Discard") { _, _ -> temp.delete(); currentReceiveName = null }
                        .setCancelable(false)
                        .show()
                }
            } catch (e: Exception) {
                runOnUiThread { toast("Received file could not be verified: ${e.localizedMessage}") }
            }
        }, "sml-file-verify").start()
    }

    private fun saveToDownloads(file: File, name: String) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, mimeFor(name))
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SML")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Unable to create Downloads entry.")
                contentResolver.openOutputStream(uri)?.use { out -> FileInputStream(file).use { it.copyTo(out) } }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
                completedIncoming[name] = uri
                addHistory("Received • $name • Saved")
                file.delete()
                currentReceiveName = null
                toast("Saved to Downloads/SML.")
                if (mode == "receive") showReceiveScreen()
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "SML")
                if (!dir.exists()) dir.mkdirs()
                val destination = uniqueFile(dir, name)
                FileInputStream(file).use { input -> FileOutputStream(destination).use { input.copyTo(it) } }
                completedIncoming[name] = Uri.fromFile(destination)
                addHistory("Received • $name • Saved")
                file.delete()
                currentReceiveName = null
                toast("Saved to Downloads/SML.")
                if (mode == "receive") showReceiveScreen()
            }
        } catch (e: Exception) {
            toast("Save failed: ${e.localizedMessage}")
        }
    }

    private fun refreshDeviceList() {
        if (!::deviceList.isInitialized || mode != "send") return
        deviceList.removeAllViews()
        if (discovered.isEmpty()) {
            deviceList.addView(emptyState("No devices found yet", "Start receiving on the other phone, then scan again."))
        } else {
            discovered.forEach { (id, name) ->
                val item = featureCard("◉", name, "Tap to request a secure connection", blue)
                item.setOnClickListener { connect(id, name) }
                deviceList.addView(item)
            }
        }
    }

    private fun stopDiscovery() {
        if (isDiscovering) client.stopDiscovery()
        isDiscovering = false
    }

    private fun stopAdvertising() {
        if (isAdvertising) client.stopAdvertising()
        isAdvertising = false
    }

    private fun stopDiscoveryAndAdvertising() {
        stopDiscovery()
        stopAdvertising()
    }

    private fun startTransferForegroundService() {
        val intent = Intent(this, SmlTransferService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
        else startService(intent)
    }

    private fun stopTransferForegroundService() {
        stopService(Intent(this, SmlTransferService::class.java))
    }

    private fun disconnect() {
        client.stopAllEndpoints()
        connectedEndpoint = null
        connectedName = ""
        stopTransferForegroundService()
        toast("Disconnected.")
        showSendScreen()
    }

    private fun openReceived(uri: Uri) {
        if (Build.VERSION.SDK_INT < 29) {
            toast("File saved in Downloads/SML. Open it using your Files app.")
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, contentResolver.getType(uri) ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (_: Exception) { toast("No compatible app found to open this file.") }
    }

    private fun addHistory(entry: String) {
        history.add(0, entry)
        while (history.size > 30) history.removeAt(history.lastIndex)
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("history", history.joinToString("\n")).apply()
        runOnUiThread { if (mode == "home") showHome() }
    }

    private fun loadHistory() {
        val saved = getSharedPreferences(PREFS, MODE_PRIVATE).getString("history", "") ?: ""
        history.clear()
        if (saved.isNotBlank()) history.addAll(saved.split("\n"))
    }

    private fun showAbout() {
        mode = "about"
        page("About SML", "Private sharing, made simple") {
            body.addView(card().apply {
                addView(label("SML", 28, navy, true))
                addView(label("Simple • Mobile • Local", 13, blue, true))
                addView(label("A lightweight Android app for sharing files directly between nearby Android devices.", 14, muted, false))
            })
            body.addView(infoRow("App version", "0.2.0 • Functional beta"))
            body.addView(infoRow("Minimum Android", "Android 8.0 (API 26)"))
            body.addView(infoRow("Developer", "HJCX Technologies"))
            body.addView(infoRow("Connectivity", "Google Nearby Connections • Offline peer-to-peer"))
            body.addView(infoRow("Advertising", "No ads or advertising SDK"))
            body.addView(infoRow("Accounts", "No account required"))
            body.addView(infoRow("Privacy", "Files are transferred directly between connected devices. No app analytics SDK is included."))
            body.addView(infoRow("Security", "Nearby Connections provides encrypted connections. Users must verify the same authentication code on both devices."))
            body.addView(infoRow("Limitations", "This beta uses Nearby Connections. Separate Wi-Fi Direct fallback and reliable background transfer service are not yet implemented."))
            body.addView(space(18))
            body.addView(label("Powered by HJCX Technologies", 14, ink, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(15), 0, dp(15)) })
            body.addView(secondaryButton("Back to home") { showHome() })
        }
    }

    private fun infoRow(title: String, value: String): View {
        val c = card()
        c.addView(label(title, 12, muted, true))
        c.addView(label(value, 14, ink, false).apply { setPadding(0, dp(4), 0, 0) })
        return c
    }

    private fun displayName(uri: Uri): String {
        var result = "shared_file"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) result = it.getString(0) ?: result
        }
        return result
    }

    private fun safeName(value: String): String =
        value.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._ -]"), "_").take(120).ifBlank { "shared_file.bin" }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun formatBytes(value: Long): String {
        if (value < 1024L) return "$value B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var amount = value.toDouble()
        var unit = -1
        while (amount >= 1024.0 && unit < units.lastIndex) {
            amount /= 1024.0
            unit++
        }
        return String.format(java.util.Locale.US, "%.1f %s", amount, units[unit])
    }

    private fun mimeFor(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    private fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name)
        var i = 1
        while (f.exists()) {
            val baseName = name.substringBeforeLast('.', name)
            val ext = if (name.contains('.')) "." + name.substringAfterLast('.') else ""
            f = File(dir, "$baseName ($i)$ext")
            i++
        }
        return f
    }

    private fun deviceName(): String = "${Build.MANUFACTURER} ${Build.MODEL}".take(32)

    private fun showHomeIfVisible() { if (mode == "home") showHome() }

    // UI helpers
    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(17), dp(16), dp(17), dp(16))
        background = rounded(white, 20, Color.rgb(231, 237, 245), 1)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
        elevation = dp(1).toFloat()
    }

    private fun featureCard(symbol: String, title: String, desc: String, accent: Int): LinearLayout {
        val box = card()
        box.orientation = LinearLayout.HORIZONTAL
        val icon = TextView(this).apply {
            text = symbol
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(accent)
            background = rounded(Color.rgb(235, 243, 255), 16)
        }
        box.addView(icon, LinearLayout.LayoutParams(dp(52), dp(52)))
        val textBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), 0, 0, 0)
            addView(label(title, 17, ink, true))
            addView(label(desc, 12, muted, false).apply { setPadding(0, dp(4), 0, 0) })
        }
        box.addView(textBox, LinearLayout.LayoutParams(0, -2, 1f))
        box.isClickable = true
        box.isFocusable = true
        return box
    }

    private fun section(title: String, subtitle: String): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(12), 0, dp(10))
            addView(label(title, 17, ink, true))
            addView(label(subtitle, 12, muted, false).apply { setPadding(0, dp(3), 0, 0) })
        }
        return wrap
    }

    private fun emptyState(title: String, desc: String): View = card().apply {
        addView(label(title, 15, ink, true))
        addView(label(desc, 12, muted, false).apply { setPadding(0, dp(5), 0, 0) })
    }

    private fun rowDot(dot: String, color: Int, text: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(label(dot, 14, color, true))
        addView(label(text, 14, ink, true).apply { setPadding(dp(8), 0, 0, dp(5)) })
    }

    private fun primaryButton(text: String, action: () -> Unit) = button(text, blue, white, action)
    private fun secondaryButton(text: String, action: () -> Unit) = button(text, Color.rgb(232, 239, 248), ink, action)
    private fun navButton(text: String, icon: String, action: () -> Unit) = button("$icon   $text", Color.rgb(232, 239, 248), ink, action)

    private fun button(text: String, bg: Int, fg: Int, action: () -> Unit): Button = Button(this).apply {
        this.text = text
        setTextColor(fg)
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        isAllCaps = false
        background = rounded(bg, 16)
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(9) }
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean): TextView = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        includeFontPadding = true
    }

    private fun space(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

    private fun rounded(color: Int, radius: Int, stroke: Int? = null, strokeWidth: Int = 1) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(strokeWidth), stroke)
        }

    private fun gradient(start: Int, end: Int, radius: Int) = GradientDrawable(
        GradientDrawable.Orientation.TL_BR, intArrayOf(start, end)
    ).apply { if (radius > 0) cornerRadius = dp(radius).toFloat() }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
