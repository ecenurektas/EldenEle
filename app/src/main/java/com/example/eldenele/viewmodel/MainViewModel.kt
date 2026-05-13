package com.example.eldenele.viewmodel

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import com.example.eldenele.models.*
import com.example.eldenele.utils.*
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*
import com.google.gson.Gson

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val prefsManager = PreferencesManager(application)
    val connectionsClient = Nearby.getConnectionsClient(application)
    private val handler = Handler(Looper.getMainLooper())
    private val pendingRemovals = mutableMapOf<String, Runnable>()

    // --- AĞ VE DURUM DEĞİŞKENLERİ ---
    val connectedEndpoints = mutableMapOf<String, DeviceInfo>()
    val discoveredDevices = mutableStateMapOf<String, DeviceInfo>()
    val connectionStates = mutableStateMapOf<String, ConnectionStatus>()
    val conversations = mutableStateMapOf<String, List<MessageData>>()
    val contactNames = mutableStateMapOf<String, String>()
    private val seenMessages = mutableSetOf<String>()

    var activeChatUserId: String? = null
    var isScanning by mutableStateOf(false)

    // --- KULLANICI BİLGİLERİ ---
    var myUserId by mutableStateOf("")
    var userName by mutableStateOf("")
    var userSurname by mutableStateOf("")
    var userAge by mutableIntStateOf(0)
    var userGender by mutableStateOf("")
    var myDeviceName by mutableStateOf("")
    var userHealthNote by mutableStateOf("")
    var userBloodType by mutableStateOf("")
    var userMedications by mutableStateOf("")
    var userEmergencyContact by mutableStateOf("")

    init {
        loadUserData()
        loadConversations()
    }

    // --- PROFİL VE VERİ YÖNETİMİ ---
    fun updateUserData(name: String, surname: String, age: Int, gender: String, health: String, blood: String, meds: String, contact: String) {
        val oldDeviceName = myDeviceName
        val newDeviceName = "$name $surname"

        userName = name; userSurname = surname; userAge = age; userGender = gender
        userHealthNote = health; userBloodType = blood; userMedications = meds; userEmergencyContact = contact
        myDeviceName = newDeviceName

        prefsManager.saveUserData(name, surname, age, gender, health, blood, meds, contact)

        if (oldDeviceName != newDeviceName && oldDeviceName.isNotBlank()) {
            val updateMsg = MessageData(type = "UPDATE_NAME", targetId = "ALL", senderId = myUserId, senderName = newDeviceName, content = newDeviceName)
            broadcastMessage(updateMsg)
        }
    }

    private fun loadUserData() {
        myUserId = prefsManager.getUserId()
        val data = prefsManager.getUserData()
        userName = data["name"] as String
        userSurname = data["surname"] as String
        userAge = data["age"] as Int
        userGender = data["gender"] as String
        userHealthNote = data["health_note"] as String
        userBloodType = data["blood_type"] as String
        userMedications = data["medications"] as String
        userEmergencyContact = data["emergency_contact"] as String

        if (userName.isNotEmpty()) myDeviceName = "$userName $userSurname"
    }

    fun saveConversations() { prefsManager.saveConversations(conversations.toMap(), contactNames.toMap()) }
    private fun loadConversations() { prefsManager.loadConversations(conversations, contactNames) }

    // --- AĞ FONKSİYONLARI ---
    fun startAdvertising() {
        val options = AdvertisingOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        connectionsClient.startAdvertising("$myUserId|$myDeviceName", getApplication<Application>().packageName, connectionLifecycleCallback, options)
    }

    fun startDiscovery() {
        val options = DiscoveryOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        connectionsClient.startDiscovery(getApplication<Application>().packageName, endpointDiscoveryCallback, options)
    }

    fun stopAllConnections() {
        isScanning = false
        connectionsClient.stopDiscovery()
        connectionsClient.stopAdvertising()
        connectionsClient.stopAllEndpoints()
        discoveredDevices.clear()
        connectedEndpoints.clear()
        connectionStates.clear()
    }

    fun handleSendMessage(targetUserId: String, text: String) {
        val hasAnyConnection = connectedEndpoints.isNotEmpty()
        val message = MessageData(type = "TEXT", targetId = targetUserId, senderId = myUserId, senderName = myDeviceName, content = text, isSent = hasAnyConnection)
        val currentMessages = conversations[targetUserId] ?: emptyList()
        conversations[targetUserId] = currentMessages + message
        saveConversations()
        seenMessages.add(message.messageId)
        if (hasAnyConnection) broadcastMessage(message)
    }

    fun sendHelpMessage(location: String) {
        val finalLocation = if (location.contains(",")) location else "KONUM_YOK"
        val safeHealthNote = userHealthNote.ifBlank { "Yok" }
        val safeMeds = userMedications.ifBlank { "Yok" }
        val safeContact = userEmergencyContact.ifBlank { "Yok" }
        val safeBlood = userBloodType.ifBlank { "Bilinmiyor" }
        val helpContent = "YARDIM ÇAĞRISI!\nİSİM: $userName $userSurname\nYAŞ: $userAge\nCİNSİYET: $userGender\nKAN GRUBU: $safeBlood\nİLAÇLAR: $safeMeds\nACİL KİŞİ: $safeContact\nSAĞLIK NOTU: $safeHealthNote\nKONUM: $finalLocation"

        val message = MessageData(type = "HELP", targetId = "ALL", senderId = myUserId, senderName = myDeviceName, content = helpContent, isSent = connectedEndpoints.isNotEmpty())
        seenMessages.add(message.messageId)
        conversations["ALL"] = (conversations["ALL"] ?: emptyList()) + message
        contactNames["ALL"] = "ACİL DURUM YAYINLARI"
        saveConversations()
        if (connectedEndpoints.isNotEmpty()) broadcastMessage(message)
    }

    private fun broadcastMessage(message: MessageData) {
        val json = Gson().toJson(message)
        val bytes = Payload.fromBytes(json.toByteArray())
        connectedEndpoints.forEach { (endpointId, _) -> connectionsClient.sendPayload(endpointId, bytes) }
    }

    fun sendReadAcksForChat(userId: String) {
        val msgs = conversations[userId] ?: return
        var change = false
        val updated = msgs.map {
            val needsUpdate = if (userId == "ALL") { it.senderId != myUserId && !it.isRead } else { it.senderId == userId && !it.isRead }
            if (needsUpdate) {
                change = true
                if (userId != "ALL") broadcastMessage(MessageData(type = "READ_ACK", targetId = userId, senderId = myUserId, senderName = myDeviceName, content = it.messageId))
                it.copy(isRead = true)
            } else it
        }
        if (change) { conversations[userId] = updated; saveConversations() }
    }

    private fun sendPendingMessages() {
        conversations.forEach { (targetId, messages) ->
            val isTargetNowConnected = connectedEndpoints.values.any { it.id == targetId }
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
                if (updated) { conversations[targetId] = mutableMsgs; saveConversations() }
            }
        }
    }

    // --- NEARBY CALLBACKS ---
    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val parts = info.endpointName.split("|")
            if (parts.isNotEmpty()) {
                val userId = parts[0]
                val userName = if (parts.size == 2 && parts[1].isNotBlank()) parts[1] else "Bilinmeyen Cihaz"
                val existingKeys = discoveredDevices.entries.filter { it.value.id == userId }.map { it.key }
                existingKeys.forEach { discoveredDevices.remove(it) }

                discoveredDevices[endpointId] = DeviceInfo(userId, userName)
                contactNames[userId] = userName
                saveConversations()

                if (!connectedEndpoints.containsKey(endpointId) && myUserId > userId) {
                    connectionsClient.requestConnection("$myUserId|$myDeviceName", endpointId, connectionLifecycleCallback)
                }
            }
        }
        override fun onEndpointLost(endpointId: String) {
            if (connectedEndpoints.containsKey(endpointId)) return
            val removeTask = Runnable { discoveredDevices.remove(endpointId); pendingRemovals.remove(endpointId) }
            pendingRemovals[endpointId] = removeTask
            handler.postDelayed(removeTask, 5000)
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            val message = Gson().fromJson(String(bytes), MessageData::class.java)

            if (seenMessages.contains(message.messageId)) return
            seenMessages.add(message.messageId)

            if (message.senderId != myUserId) broadcastMessage(message)

            if (message.targetId == myUserId || message.targetId == "ALL") {
                when (message.type) {
                    "DELIVERED_ACK" -> {
                        conversations.forEach { (uid, msgs) ->
                            val updated = msgs.map { if (it.messageId == message.content && !it.isRead) it.copy(isSent = true) else it }
                            if (updated != msgs) { conversations[uid] = updated; saveConversations() }
                        }
                    }
                    "READ_ACK" -> {
                        conversations.forEach { (uid, msgs) ->
                            val updated = msgs.map { if (it.messageId == message.content) it.copy(isSent = true, isRead = true) else it }
                            if (updated != msgs) { conversations[uid] = updated; saveConversations() }
                        }
                    }
                    else -> {
                        val conversationKey = if (message.targetId == "ALL") "ALL" else message.senderId
                        val isCurrentlyReading = activeChatUserId == message.senderId || (activeChatUserId == "ALL" && message.targetId == "ALL")
                        val msgToSave = message.copy(isRead = isCurrentlyReading)

                        if (!isCurrentlyReading && message.senderId != myUserId) {
                            sendSystemNotification(getApplication(), message.senderName, message.content)
                        }
                        conversations[conversationKey] = (conversations[conversationKey] ?: emptyList()) + msgToSave
                        if (message.targetId == "ALL") contactNames["ALL"] = "ACİL DURUM YAYINLARI"
                        saveConversations()

                        if (message.targetId == myUserId) {
                            val ackType = if (isCurrentlyReading) "READ_ACK" else "DELIVERED_ACK"
                            broadcastMessage(MessageData(type = ackType, targetId = message.senderId, senderId = myUserId, senderName = myDeviceName, content = message.messageId))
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
            val userId = if (parts.isNotEmpty()) parts[0] else "UnknownID"
            val nameFromEndpoint = if (parts.size >= 2) parts[1] else "Bilinmeyen Cihaz"

            connectionStates[userId] = ConnectionStatus.CONNECTING
            contactNames[userId] = nameFromEndpoint
            discoveredDevices[endpointId] = DeviceInfo(userId, nameFromEndpoint)
            connectedEndpoints[endpointId] = DeviceInfo(userId, nameFromEndpoint)
            saveConversations()
        }
        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val userId = connectedEndpoints[endpointId]?.id
            if (result.status.isSuccess) {
                userId?.let { connectionStates[it] = ConnectionStatus.CONNECTED; sendPendingMessages() }
            } else userId?.let { connectionStates[it] = ConnectionStatus.DISCONNECTED }
        }
        override fun onDisconnected(endpointId: String) {
            val userId = connectedEndpoints[endpointId]?.id
            userId?.let { connectionStates[it] = ConnectionStatus.DISCONNECTED }
            connectedEndpoints.remove(endpointId)
        }
    }
}