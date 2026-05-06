package com.example.eldenele

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.google.android.gms.location.*
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.scale

// --- VERİ MODELLERİ VE DURUMLAR ---

enum class ConnectionStatus { CONNECTING, CONNECTED, DISCONNECTED }

data class MessageData(
    val messageId: String = UUID.randomUUID().toString(),
    val type: String,
    val targetId: String,
    val senderId: String,
    val senderName: String,
    val content: String,
    var isSent: Boolean = true,
    var isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class DeviceInfo(
    val id: String,
    val name: String
)

@SuppressLint("MissingPermission")
class MainActivity : ComponentActivity() {
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var connectionsClient: ConnectionsClient
    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val pendingRemovals = mutableMapOf<String, Runnable>()

    // Ağ ve Durum Değişkenleri
    private val connectedEndpoints = mutableMapOf<String, DeviceInfo>()
    private val discoveredDevices = mutableStateMapOf<String, DeviceInfo>()
    private val connectionStates = mutableStateMapOf<String, ConnectionStatus>()
    private val conversations = mutableStateMapOf<String, List<MessageData>>()
    private val contactNames = mutableStateMapOf<String, String>()

    private val seenMessages = mutableSetOf<String>()
    private var activeChatUserId: String? = null

    // Kullanıcı Bilgileri
    private var myUserId by mutableStateOf("")
    private var userName by mutableStateOf("")
    private var userSurname by mutableStateOf("")
    private var userAge by mutableIntStateOf(0)
    private var userGender by mutableStateOf("")
    private var myDeviceName by mutableStateOf("")
    private var userHealthNote by mutableStateOf("")
    private var userBloodType by mutableStateOf("")
    private var userMedications by mutableStateOf("")
    private var userEmergencyContact by mutableStateOf("")

    private val requestPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkAndRequestPermissions()

        val prefs = getSharedPreferences("user_prefs", MODE_PRIVATE)

        myUserId = prefs.getString("user_id", "") ?: ""
        if (myUserId.isEmpty()) {
            myUserId = UUID.randomUUID().toString()
            prefs.edit { putString("user_id", myUserId) }
        }

        userName = prefs.getString("name", "") ?: ""
        userSurname = prefs.getString("surname", "") ?: ""
        userAge = prefs.getInt("age", 0)
        userGender = prefs.getString("gender", "") ?: ""
        userHealthNote = prefs.getString("health_note", "") ?: ""
        userBloodType = prefs.getString("blood_type", "") ?: ""
        userMedications = prefs.getString("medications", "") ?: ""
        userEmergencyContact = prefs.getString("emergency_contact", "") ?: ""

        if (userName.isNotEmpty()) {
            myDeviceName = "$userName $userSurname"
        }

        connectionsClient = Nearby.getConnectionsClient(this)
        mediaPlayer = MediaPlayer.create(this, R.raw.siren)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        loadConversations()

        setContent {
            var selectedUserId by remember { mutableStateOf<String?>(null) }
            var currentTab by remember { mutableIntStateOf(0) }

            LaunchedEffect(selectedUserId) {
                activeChatUserId = selectedUserId
                if (selectedUserId != null) {
                    sendReadAcksForChat(selectedUserId!!)
                }
            }

            MaterialTheme {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .imePadding(),
                    bottomBar = {
                        if (userName.isNotEmpty() && selectedUserId == null) {
                            NavigationBar {
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.Warning, contentDescription = "SOS") },
                                    label = { Text("SOS") },
                                    selected = currentTab == 0,
                                    onClick = { currentTab = 0 }
                                )
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.Place, contentDescription = "Yakındakiler") },
                                    label = { Text("Yakındakiler") },
                                    selected = currentTab == 1,
                                    onClick = { currentTab = 1 }
                                )
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.Email, contentDescription = "Sohbetler") },
                                    label = { Text("Sohbetler") },
                                    selected = currentTab == 2,
                                    onClick = { currentTab = 2 }
                                )
                                NavigationBarItem(
                                    icon = { Icon(Icons.Default.Person, contentDescription = "Profil") },
                                    label = { Text("Profil") },
                                    selected = currentTab == 3,
                                    onClick = { currentTab = 3 }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        if (userName.isEmpty()) {
                            UserInfoScreen { name, surname, age, gender, health, bloodtype, meds, emergencycontact ->
                                userName = name
                                userSurname = surname
                                userAge = age
                                userGender = gender
                                userHealthNote = health
                                userBloodType = bloodtype
                                userMedications = meds
                                userEmergencyContact = emergencycontact
                                myDeviceName = "$name $surname"
                                prefs.edit {
                                    putString("name", name)
                                    putString("surname", surname)
                                    putInt("age", age)
                                    putString("gender", gender)
                                    putString("health", health)
                                    putString("bloodtype", bloodtype)
                                    putString("meds", meds)
                                    putString("emergencycontact", emergencycontact)
                                }
                            }
                        } else if (selectedUserId != null) {
                            // 1. Değeri anlık olarak sabit ve güvenli bir değişkene kopyalıyoruz
                            val currentId = selectedUserId

                            if (currentId != null) {
                                BackHandler { selectedUserId = null }

                                // 2. Artık !! kullanmadan güvenle currentId üzerinden verileri çekiyoruz
                                val messages = conversations[currentId] ?: emptyList()
                                val chatDisplayName = contactNames[currentId] ?: "Bilinmeyen Kişi"

                                ChatScreen(
                                    chatName = chatDisplayName,
                                    messages = messages,
                                    myUserId = myUserId,
                                    connectionStatus = connectionStates[currentId],
                                    onBackClick = { selectedUserId = null },
                                    onSendMessage = { text -> handleSendMessage(currentId, text) }
                                )
                            }
                        } else {
                            when (currentTab) {
                                0 -> SosScreen(
                                    onStartBroadcasting = {
                                        startAdvertising()
                                        startDiscovery()
                                    },
                                    onBroadcastHelp = { fetchLocation { loc -> sendHelpMessage(loc) } },
                                    onToggleSiren = { isPlaying ->
                                        if (isPlaying) {
                                            mediaPlayer?.start()
                                        } else {
                                            mediaPlayer?.pause()
                                            mediaPlayer?.seekTo(0)
                                        }
                                    }
                                )
                                1 -> NearbyControlScreen(
                                    devices = discoveredDevices.values.toList(),
                                    myName = myDeviceName,
                                    onDeviceSelected = { id -> selectedUserId = id }
                                )
                                2 -> ChatHistoryScreen(
                                    conversations = conversations,
                                    contactNames = contactNames,
                                    onChatSelected = { id -> selectedUserId = id }
                                )
                                3 -> ProfileScreen(
                                    currentName = userName,
                                    currentSurname = userSurname,
                                    currentAge = userAge,
                                    currentGender = userGender,
                                    currentHealthNote = userHealthNote,
                                    currentBloodType = userBloodType,
                                    currentMeds = userMedications,
                                    currentEmergencyContact = userEmergencyContact,
                                ) { n, s, a, g, h, b, m, ec ->
                                    val oldDeviceName = myDeviceName
                                    val newDeviceName = "$n $s"

                                    userName = n
                                    userSurname = s
                                    userAge = a
                                    userGender = g
                                    userHealthNote = h
                                    userBloodType = b
                                    userMedications = m
                                    userEmergencyContact = ec
                                    myDeviceName = newDeviceName

                                    prefs.edit {
                                        putString("name", n)
                                        putString("surname", s)
                                        putInt("age", a)
                                        putString("gender", g)
                                        putString("health_note", h)
                                        putString("blood_type", userBloodType)
                                        putString("medications", userMedications)
                                        putString("emergency_contact", userEmergencyContact)
                                    }

                                    if (oldDeviceName != newDeviceName) {
                                        val updateMsg = MessageData(
                                            type = "UPDATE_NAME",
                                            targetId = "ALL",
                                            senderId = myUserId,
                                            senderName = newDeviceName,
                                            content = newDeviceName
                                        )
                                        broadcastMessage(updateMsg)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- VERİTABANI İŞLEMLERİ ---
    private fun saveConversations() {
        val prefs = getSharedPreferences("chat_prefs", MODE_PRIVATE)
        val jsonMsgs = Gson().toJson(conversations.toMap())
        val jsonNames = Gson().toJson(contactNames.toMap())
        prefs.edit {
            putString("history", jsonMsgs)
            putString("contacts", jsonNames)
        }
    }

    private fun loadConversations() {
        val prefs = getSharedPreferences("chat_prefs", MODE_PRIVATE)

        val jsonMsgs = prefs.getString("history", null)
        if (jsonMsgs != null) {
            val type = object : TypeToken<Map<String, List<MessageData>>>() {}.type
            val map: Map<String, List<MessageData>> = Gson().fromJson(jsonMsgs, type)
            map.forEach { (id, msgs) -> conversations[id] = msgs }
        }

        val jsonNames = prefs.getString("contacts", null)
        if (jsonNames != null) {
            val type = object : TypeToken<Map<String, String>>() {}.type
            val map: Map<String, String> = Gson().fromJson(jsonNames, type)
            map.forEach { (id, name) -> contactNames[id] = name }
        }
    }

    // --- MESH MESAJLAŞMA MANTIĞI ---
    private fun handleSendMessage(targetUserId: String, text: String) {
        val hasAnyConnection = connectedEndpoints.isNotEmpty()

        val message = MessageData(
            type = "TEXT",
            targetId = targetUserId,
            senderId = myUserId,
            senderName = myDeviceName,
            content = text,
            isSent = hasAnyConnection // Eğer ağda birileri varsa iletildi say, yoksa beklemede kal
        )

        // Kendi ekranımızda göster
        val currentMessages = conversations[targetUserId] ?: emptyList()
        conversations[targetUserId] = currentMessages + message
        saveConversations()

        // Yankı engelleme için kendi mesajımızı "gördük" kabul edelim
        seenMessages.add(message.messageId)

        if (hasAnyConnection) broadcastMessage(message)
    }

    private fun broadcastMessage(message: MessageData) {
        val json = Gson().toJson(message)
        val bytes = Payload.fromBytes(json.toByteArray())
        connectedEndpoints.forEach { (endpointId, _) -> connectionsClient.sendPayload(endpointId, bytes) }
    }

    private fun sendPendingMessages() {
        // Ağda biri belirdiğinde tüm sohbetleri kontrol et
        conversations.forEach { (targetId, messages) ->
            // Eğer bu sohbetin hedefi şu an ağımızdaysa (Bize direkt veya başkası üzerinden bağlanmışsa)
            val isTargetNowConnected = connectedEndpoints.values.any { it.id == targetId }

            // Hedef bağlıysa veya mesaj HERKESE (ALL) gidecek bir mesajsa salla gitsin
            if (isTargetNowConnected || targetId == "ALL") {
                val mutableMsgs = messages.toMutableList()
                var updated = false
                for (i in mutableMsgs.indices) {
                    if (!mutableMsgs[i].isSent) {
                        broadcastMessage(mutableMsgs[i])
                        mutableMsgs[i] = mutableMsgs[i].copy(isSent = true)
                        updated = true
                    }
                }
                if (updated) {
                    conversations[targetId] = mutableMsgs
                    saveConversations()
                }
            }
        }
    }

    private fun sendHelpMessage(location: String) {
        val safeHealthNote = userHealthNote.ifBlank { "Yok" }
        val safeMeds = userMedications.ifBlank { "Yok" }
        val safeContact = userEmergencyContact.ifBlank { "Yok" }
        val safeBlood = userBloodType.ifBlank { "Bilinmiyor" }
        val helpContent = "YARDIM ÇAĞRISI!" +
                "\nİSİM: $userName $userSurname" +
                "\nYAŞ: $userAge" +
                "\nCİNSİYET: $userGender" +
                "\nKAN GRUBU: $safeBlood" +
                "\nİLAÇLAR: $safeMeds" +
                "\nACİL KİŞİ: $safeContact" +
                "\nSAĞLIK NOTU: $safeHealthNote" +
                "\nKONUM: $location"
        val message = MessageData(
            type = "HELP",
            targetId = "ALL",
            senderId = myUserId,
            senderName = myDeviceName,
            content = helpContent,
            isSent = connectedEndpoints.isNotEmpty()
        )
        seenMessages.add(message.messageId)
        val current = conversations["ALL"] ?: emptyList()
        conversations["ALL"] = current + message
        contactNames["ALL"] = "ACİL DURUM YAYINLARI"
        saveConversations()

        if (connectedEndpoints.isNotEmpty()) broadcastMessage(message)
    }

    // 1. İletildi
    private fun markMessageAsDelivered(mid: String) {
        conversations.forEach { (uid, msgs) ->
            // Eğer zaten okunmuşsa, iletildiye geri düşürme (!it.isRead)
            val updated = msgs.map { if (it.messageId == mid && !it.isRead) it.copy(isSent = true) else it }
            if (updated != msgs) { conversations[uid] = updated; saveConversations() }
        }
    }

    // 2. Okundu
    private fun markMessageAsRead(mid: String) {
        conversations.forEach { (uid, msgs) ->
            val updated = msgs.map { if (it.messageId == mid) it.copy(isSent = true, isRead = true) else it }
            if (updated != msgs) { conversations[uid] = updated; saveConversations() }
        }
    }

    // 3. Sohbet ekranı açıldığında okunmamış tüm eski mesajlara "Okudum" onayı
    private fun sendReadAcksForChat(userId: String) {
        val msgs = conversations[userId] ?: return
        var change = false
        val updated = msgs.map {
            // Eğer mesaj bana geldiyse ve henüz okundu onayı atmadıysam
            if (it.senderId == userId && !it.isRead) {
                change = true
                val ack = MessageData(type = "READ_ACK", targetId = userId, senderId = myUserId, senderName = myDeviceName, content = it.messageId)
                broadcastMessage(ack)
                it.copy(isRead = true)
            } else it
        }
        if (change) { conversations[userId] = updated; saveConversations() }
    }

    // --- GOOGLE NEARBY CALLBACKS ---
    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val parts = info.endpointName.split("|")
            if (parts.size == 2) {
                val userId = parts[0]
                val userName = parts[1]

                val existingKeys = discoveredDevices.entries.filter { it.value.id == userId }.map { it.key }
                existingKeys.forEach { discoveredDevices.remove(it) }

                discoveredDevices[endpointId] = DeviceInfo(userId, userName)
                contactNames[userId] = userName
                saveConversations()

                if (!connectedEndpoints.containsKey(endpointId)) {
                    // Alfabetik üstünlük (Tie-Breaker): Çarpışmayı (Collision) engeller
                    if (myUserId > userId) {
                        val authName = "$myUserId|$myDeviceName"
                        connectionsClient.requestConnection(authName, endpointId, connectionLifecycleCallback)
                            .addOnFailureListener { Log.d("NEARBY", "Bağlantı çarpışması yutuldu.") }
                    }
                }
            }
        }
        override fun onEndpointLost(endpointId: String) {
            if (connectedEndpoints.containsKey(endpointId)) return
            val removeTask = Runnable {
                discoveredDevices.remove(endpointId)
                pendingRemovals.remove(endpointId)
            }
            pendingRemovals[endpointId] = removeTask
            handler.postDelayed(removeTask, 5000)
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            val message = Gson().fromJson(String(bytes), MessageData::class.java)

            // 1. DÖNGÜ ENGELLEYİCİ: Aynı mesajı iki kere işleme
            if (seenMessages.contains(message.messageId)) return
            seenMessages.add(message.messageId)

            // 2. YÖNLENDİRME (ROUTING): Mesaj benden çıkmadıysa, etrafımdakilere yaymaya devam et
            if (message.senderId != myUserId) broadcastMessage(message)

            // 3. EKRANDA GÖSTERME VE ONAY (ACK): Mesaj bana veya herkese geldiyse
            if (message.targetId == myUserId || message.targetId == "ALL") {

                // 1. Durum: Bu bir "İLETİLDİ" onayıysa
                if (message.type == "DELIVERED_ACK") {
                    markMessageAsDelivered(message.content)
                }
                // 2. Durum: Bu bir "OKUNDU" onayıysa
                else if (message.type == "READ_ACK") {
                    markMessageAsRead(message.content)
                }
                // 3. Durum: Normal bir metin mesajıysa
                else {
                    val conversationKey = if (message.targetId == "ALL") "ALL" else message.senderId
                    val current = conversations[conversationKey] ?: emptyList()

                    // Gözcü Kontrolü: Şu an kullanıcının ekranında bu sohbet mi açık?
                    val isCurrentlyReading = activeChatUserId == message.senderId
                    val msgToSave = message.copy(isRead = isCurrentlyReading) // Açıksa direkt okundu kaydet

                    conversations[conversationKey] = current + msgToSave
                    if (message.targetId == "ALL") contactNames["ALL"] = "ACİL DURUM YAYINLARI"
                    saveConversations()

                    // Gönderen kişiye geri "Onay" fırlat
                    if (message.targetId == myUserId) {
                        if (isCurrentlyReading) {
                            broadcastMessage(MessageData(type = "READ_ACK", targetId = message.senderId, senderId = myUserId, senderName = myDeviceName, content = message.messageId))
                        } else {
                            broadcastMessage(MessageData(type = "DELIVERED_ACK", targetId = message.senderId, senderId = myUserId, senderName = myDeviceName, content = message.messageId))
                        }
                    }
                }
            }
        }
        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            connectionsClient.acceptConnection(endpointId, payloadCallback)
            val parts = info.endpointName.split("|")
            if (parts.size == 2) {
                val userId = parts[0]
                val userName = parts[1]

                connectionStates[userId] = ConnectionStatus.CONNECTING
                val device = DeviceInfo(userId, userName)
                connectedEndpoints[endpointId] = device
                contactNames[userId] = userName
                saveConversations()
            }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val userId = connectedEndpoints[endpointId]?.id
            if (result.status.isSuccess) {
                userId?.let {
                    connectionStates[it] = ConnectionStatus.CONNECTED
                    sendPendingMessages() // Biri ağa katıldığında bekleyen mesajları dağıt
                }
            } else userId?.let { connectionStates[it] = ConnectionStatus.DISCONNECTED }
        }

        override fun onDisconnected(endpointId: String) {
            val userId = connectedEndpoints[endpointId]?.id
            userId?.let { connectionStates[it] = ConnectionStatus.DISCONNECTED }
            connectedEndpoints.remove(endpointId)
        }
    }

    // --- SİSTEM FONKSİYONLARI ---
    private fun checkAndRequestPermissions() {
        val requiredPermissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) requiredPermissions.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            requiredPermissions.add(Manifest.permission.BLUETOOTH_SCAN)
            requiredPermissions.add(Manifest.permission.BLUETOOTH_CONNECT)
            requiredPermissions.add(Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            requiredPermissions.add(Manifest.permission.BLUETOOTH)
            requiredPermissions.add(Manifest.permission.BLUETOOTH_ADMIN)
        }
        requiredPermissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
        requiredPermissions.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        val missingPermissions = requiredPermissions.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missingPermissions.isNotEmpty()) requestPermissionLauncher.launch(missingPermissions.toTypedArray())
    }

    private fun startAdvertising() {
        val options = AdvertisingOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        val payloadName = "$myUserId|$myDeviceName"
        connectionsClient.startAdvertising(payloadName, packageName, connectionLifecycleCallback, options)
    }

    private fun startDiscovery() {
        val options = DiscoveryOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        connectionsClient.startDiscovery(packageName, endpointDiscoveryCallback, options)
    }

    private fun fetchLocation(cb: (String) -> Unit) {
        // 1. İzin Kontrolü
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            cb("Konum İzni Yok")
            return
        }

        // 2. Cihazın Konum (GPS) Sensörü Açık Mı Kontrolü
        val locationManager = getSystemService(LOCATION_SERVICE) as android.location.LocationManager
        if (!locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) &&
            !locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)) {
            cb("Lütfen Telefonun Konumunu (GPS) Açın")
            return
        }

        // 3. İç mekanlarda da çalışabilmesi için "BALANCED" (Baz istasyonu + Wi-Fi + GPS) kullanıyoruz
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, CancellationTokenSource().token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    cb("${loc.latitude}, ${loc.longitude}")
                } else {
                    // 4. FALLBACK: Eğer anlık bulamazsa, önbellekteki son konumu getir
                    fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) cb("${lastLoc.latitude}, ${lastLoc.longitude}")
                        else cb("Konum Bulunamadı")
                    }
                }
            }
            .addOnFailureListener {
                cb("Konum Servisi Hatası")
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaPlayer?.release()
        connectionsClient.stopAllEndpoints()
    }
}

// --- TEMA VE UI BİLEŞENLERİ ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenderDropdownMenu(selectedGender: String, onGenderSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf("Kadın", "Erkek", "Belirtmek İstemiyorum")
    val focusManager = LocalFocusManager.current

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedGender,
            onValueChange = {},
            readOnly = true,
            label = { Text("Cinsiyet") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { selectionOption ->
                DropdownMenuItem(
                    text = { Text(selectionOption) },
                    onClick = {
                        onGenderSelected(selectionOption)
                        expanded = false
                        focusManager.clearFocus()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BloodTypeDropdown(selected: String, onSelected: (String) -> Unit) {
    var exp by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val bloodTypes = listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "0+", "0-", "Bilinmiyor")

    ExposedDropdownMenuBox(expanded = exp, onExpandedChange = { exp = !exp }) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text("Kan Grubu") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(exp) },
            modifier = Modifier
                .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = exp, onDismissRequest = { exp = false }) {
            bloodTypes.forEach {
                DropdownMenuItem(
                    text = { Text(it) },
                    onClick = {
                        onSelected(it)
                        exp = false
                        focusManager.clearFocus()
                    }
                )
            }
        }
    }
}

@Composable
fun UserInfoScreen(onSave: (String, String, Int, String, String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var surname by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var healthNote by remember { mutableStateOf("") }
    var bloodtype by remember { mutableStateOf("") }
    var meds by remember { mutableStateOf("") }
    var emergencycontact by remember { mutableStateOf("") }

    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current

    Surface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Afet Ağına Kayıt Ol", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(20.dp))

            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Ad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(value = surname, onValueChange = { surname = it }, label = { Text("Soyad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(value = ageText, onValueChange = { ageText = it }, label = { Text("Yaş") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))

            GenderDropdownMenu(selectedGender = gender, onGenderSelected = { gender = it })
            Spacer(modifier = Modifier.height(10.dp))

            BloodTypeDropdown(selected = bloodtype, onSelected = { bloodtype = it })
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(value = meds, onValueChange = { meds = it }, label = { Text("Düzenli İlaçlar") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(value = emergencycontact, onValueChange = { emergencycontact = it }, label = { Text("Acil Durum Kişisi / Telefon Numarası") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(value = healthNote, onValueChange = { healthNote = it }, label = { Text("Sağlık Notu") }, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(15.dp))

            Button(
                onClick = {
                    focusManager.clearFocus()
                    if (name.isNotBlank() && surname.isNotBlank() && gender.isNotBlank() && healthNote.isNotBlank()) {
                        val age = ageText.toIntOrNull() ?: 0
                        onSave(name.trim(), surname.trim(), age, gender.trim(), healthNote.trim(), bloodtype.trim(), meds.trim(), emergencycontact.trim())
                    }
                },
                modifier = Modifier.fillMaxWidth(0.7f)
            ) {
                Text("Ağa Katıl")
            }
        }
    }
}

@Composable
fun ProfileScreen(
    currentName: String,
    currentSurname: String,
    currentAge: Int,
    currentGender: String,
    currentHealthNote: String,
    currentBloodType: String,
    currentMeds: String,
    currentEmergencyContact: String,
    onSave: (String, String, Int, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var surname by remember { mutableStateOf(currentSurname) }
    var ageText by remember { mutableStateOf(if (currentAge == 0) "" else currentAge.toString()) }
    var gender by remember { mutableStateOf(currentGender) }
    var healthNote by remember { mutableStateOf(currentHealthNote) }
    var bloodtype by remember { mutableStateOf(currentBloodType) }
    var meds by remember { mutableStateOf(currentMeds) }
    var emergencycontact by remember { mutableStateOf(currentEmergencyContact) }
    var showSuccessMessage by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(30.dp))
        Text("Profilimi Düzenle", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(30.dp))

        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Ad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(value = surname, onValueChange = { surname = it }, label = { Text("Soyad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(value = ageText, onValueChange = { ageText = it }, label = { Text("Yaş") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))

        GenderDropdownMenu(selectedGender = gender, onGenderSelected = { gender = it })
        Spacer(modifier = Modifier.height(10.dp))

        BloodTypeDropdown(selected = bloodtype, onSelected = { bloodtype = it })
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(value = meds, onValueChange = { meds = it }, label = { Text("Düzenli İlaçlar") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(value = emergencycontact, onValueChange = { emergencycontact = it }, label = { Text("Acil Durum Kişisi / Telefon Numarası") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(value = healthNote, onValueChange = { healthNote = it }, label = { Text("Sağlık Notu") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Spacer(modifier = Modifier.height(15.dp))

        Button(
            onClick = {
                focusManager.clearFocus()
                if (name.isNotBlank() && surname.isNotBlank() && gender.isNotBlank()) {
                    val age = ageText.toIntOrNull() ?: 0
                    onSave(name.trim(), surname.trim(), age, gender.trim(), healthNote.trim(), bloodtype.trim(), meds.trim(), emergencycontact.trim())
                    showSuccessMessage = true
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Değişiklikleri Kaydet", fontWeight = FontWeight.Bold)
        }

        if (showSuccessMessage) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Profil başarıyla güncellendi!", color = Color.Green, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ChatHistoryScreen(
    conversations: Map<String, List<MessageData>>,
    contactNames: Map<String, String>,
    onChatSelected: (String) -> Unit
) {
    Column(modifier = Modifier
        .fillMaxSize()
        .padding(16.dp)) {
        Text("Geçmiş Sohbetler", style = MaterialTheme.typography.titleLarge)
        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

        if (conversations.isEmpty()) {
            Text("Henüz bir sohbet geçmişi yok.", color = Color.Gray)
        } else {
            LazyColumn {
                val sortedKeys = conversations.keys.sortedByDescending { it == "ALL" }

                items(sortedKeys) { uid ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onChatSelected(uid) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (uid == "ALL") MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Text(
                            text = contactNames[uid] ?: "Bilinmeyen",
                            modifier = Modifier.padding(16.dp),
                            fontWeight = FontWeight.Bold,
                            color = if (uid == "ALL") MaterialTheme.colorScheme.onErrorContainer else Color.Unspecified
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NearbyControlScreen(
    devices: List<DeviceInfo>,
    myName: String,
    onDeviceSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        Text("Cihaz: $myName", style = MaterialTheme.typography.titleMedium, color = Color.Gray)

        Spacer(modifier = Modifier.height(20.dp))
        Text("Yakındaki Kişiler", style = MaterialTheme.typography.titleMedium)

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

        if (devices.isEmpty()) {
            Text("Kimse bulunamadı...", color = Color.Gray)
        } else {
            LazyColumn {
                items(devices) { device ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onDeviceSelected(device.id) }
                    ) {
                        Text(text = device.name, modifier = Modifier.padding(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(
    chatName: String,
    messages: List<MessageData>,
    myUserId: String,
    connectionStatus: ConnectionStatus?,
    onBackClick: () -> Unit,
    onSendMessage: (String) -> Unit
) {
    var typedMessage by remember { mutableStateOf("") }
    val isConnecting = connectionStatus == ConnectionStatus.CONNECTING
    val isReady = !isConnecting

    val focusManager = LocalFocusManager.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = {focusManager.clearFocus(); onBackClick() }) { Text("< Geri") }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(chatName, color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = when {
                        chatName.contains("ACİL") -> "Tüm Ağa Yayın Yapılır"
                        connectionStatus == ConnectionStatus.CONNECTING -> "Doğrudan Bağlanıyor..."
                        connectionStatus == ConnectionStatus.CONNECTED -> "Doğrudan Bağlı"
                        else -> "Cihaz Uzakta Olabilir"
                    },
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                reverseLayout = true
            ) {
                items(messages.reversed()) { msg ->
                    val isMe = msg.senderId == myUserId
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (!isMe && chatName.contains("ACİL")) {
                                    Text(msg.senderName, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                                }
                                Text(text = msg.content)
                                if (isMe) {
                                    val statusText = when {
                                        msg.isRead -> "Okundu ✓"
                                        msg.isSent -> "İletildi ✓"
                                        else -> "Ağda Bekliyor ◔"
                                    }
                                    val statusColor = when {
                                        msg.isRead -> Color(0xFF006400)
                                        msg.isSent -> Color.DarkGray
                                        else -> Color.Red
                                    }
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isConnecting) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Black.copy(alpha = 0.6f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = Color.White)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Güvenli Bağlantı Kuruluyor...", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = typedMessage,
                onValueChange = { typedMessage = it },
                modifier = Modifier.weight(1f),
                enabled = isReady,
                placeholder = { Text(if (isReady) "Mesaj yaz..." else "Bağlantı bekleniyor...") }
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    if (typedMessage.isNotBlank()) {
                        onSendMessage(typedMessage)
                        typedMessage = ""
                    }
                },
                enabled = isReady
            ) {
                Text("Gönder")
            }
        }
    }
}

@Composable
fun SosScreen(
    onStartBroadcasting: () -> Unit,
    onBroadcastHelp: () -> Unit,
    onToggleSiren: (Boolean) -> Unit
) {
    var isSirenActive by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        onStartBroadcasting()
    }

    val buttonScale by animateFloatAsState(
        targetValue = if (isSirenActive) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "scale"
    )

    val buttonElevation by animateDpAsState(
        targetValue = if (isSirenActive) 0.dp else 16.dp,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "elevation"
    )

    val buttonColor by animateColorAsState(
        targetValue = if (isSirenActive) Color(0xFF8B0000) else Color(0xFFFF0000),
        label = "color"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Button(
            onClick = {
                focusManager.clearFocus()
                onBroadcastHelp() },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B0000)),
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(65.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                "Acil Durum Mesajı Gönder",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }

        Spacer(modifier = Modifier.height(80.dp))


        Box(contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.size(250.dp),
                shape = CircleShape,
                color = Color.LightGray
            ) {}
            Surface(
                shape = CircleShape,
                color = buttonColor,
                shadowElevation = buttonElevation,
                modifier = Modifier
                    .size(220.dp)
                    .scale(buttonScale)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isSirenActive = !isSirenActive
                        onToggleSiren(isSirenActive)
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = if (isSirenActive) "SİRENİ\nSUSTUR" else "SİREN\nÇAL",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}
