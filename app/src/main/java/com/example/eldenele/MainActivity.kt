package com.example.eldenele

import com.example.eldenele.ui.*
import com.example.eldenele.ui.theme.EldenEleTheme
import com.example.eldenele.utils.*
import com.example.eldenele.viewmodel.MainViewModel

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var mediaPlayer: MediaPlayer? = null
    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkAndRequestPermissions()

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        mediaPlayer = MediaPlayer.create(this, R.raw.siren)

        // ağ başlatımı
        viewModel.startAdvertising()
        viewModel.startDiscovery()

        // uygulama kapatıldığında servisin çalışması
        val serviceIntent = Intent(this, EldenEleService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(serviceIntent) else startService(
            serviceIntent
        )

        setContent {
            var selectedUserId by remember { mutableStateOf<String?>(null) }
            var currentTab by remember { mutableIntStateOf(0) }
            var isBlackMode by remember { mutableStateOf(viewModel.prefsManager.getSavedBlackMode()) }

            // geri butonu
            BackHandler(enabled = currentTab != 0 || selectedUserId != null) {
                selectedUserId = null
                currentTab = 0
            }

            // aktif sohbet değiştirilirse
            LaunchedEffect(selectedUserId) {
                viewModel.activeChatUserId = selectedUserId
                if (selectedUserId != null) {
                    viewModel.sendReadAcksForChat(selectedUserId!!)
                }
                // bildirim temizliği
                val notificationManager =
                    getSystemService(android.app.NotificationManager::class.java)
                notificationManager.cancelAll()
            }

            EldenEleTheme(isBlackMode = isBlackMode) {
                Scaffold(
                    modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding(),
                    bottomBar = {
                        //alt menünün sadece kullanıcı kayıtlıysa ya da sohbet ekranında değilse gözükmesi
                        if (viewModel.userName.isNotEmpty() && selectedUserId == null) {
                            NavigationBar {
                                NavigationBarItem(
                                    icon = {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = "SOS"
                                        )
                                    },
                                    label = { Text("SOS") },
                                    selected = currentTab == 0,
                                    onClick = { currentTab = 0 })
                                NavigationBarItem(
                                    icon = {
                                        Icon(
                                            Icons.Default.Place,
                                            contentDescription = "Yakındakiler"
                                        )
                                    },
                                    label = { Text("Yakındakiler") },
                                    selected = currentTab == 1,
                                    onClick = { currentTab = 1 })

                                val totalUnread = viewModel.conversations.values.flatten()
                                    .count { !it.isRead && it.senderId != viewModel.myUserId }
                                NavigationBarItem(
                                    icon = {
                                        if (totalUnread > 0) BadgedBox(badge = {
                                            Badge {
                                                Text(
                                                    totalUnread.toString()
                                                )
                                            }
                                        }) {
                                            Icon(
                                                Icons.Default.Email,
                                                contentDescription = "Sohbetler"
                                            )
                                        }
                                        else Icon(
                                            Icons.Default.Email,
                                            contentDescription = "Sohbetler"
                                        )
                                    },
                                    label = { Text("Sohbetler") },
                                    selected = currentTab == 2,
                                    onClick = { currentTab = 2 }
                                )
                                NavigationBarItem(
                                    icon = {
                                        Icon(
                                            Icons.Default.Person,
                                            contentDescription = "Profil"
                                        )
                                    },
                                    label = { Text("Profil") },
                                    selected = currentTab == 3,
                                    onClick = { currentTab = 3 })
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        // kullanıcı kayıtlı değilse
                        if (viewModel.userName.isEmpty()) {
                            UserInfoScreen { name, surname, age, gender, health, bloodtype, meds, emergencycontact ->
                                viewModel.updateUserData(
                                    name,
                                    surname,
                                    age,
                                    gender,
                                    health,
                                    bloodtype,
                                    meds,
                                    emergencycontact
                                )
                            }
                        }
                        // sohbet ekranı içerisindeyse
                        else if (selectedUserId != null) {
                            val currentId = selectedUserId!!
                            val messages = viewModel.conversations[currentId] ?: emptyList()
                            val chatDisplayName =
                                viewModel.contactNames[currentId] ?: "Bilinmeyen Kişi"

                            ChatScreen(
                                chatName = chatDisplayName,
                                messages = messages,
                                myUserId = viewModel.myUserId,
                                connectionStatus = viewModel.connectionStates[currentId],
                                onBackClick = { selectedUserId = null },
                                onSendMessage = { text ->
                                    viewModel.handleSendMessage(
                                        currentId,
                                        text
                                    )
                                }
                            )
                        }
                        // menü sekmelerindeyse
                        else {
                            when (currentTab) {
                                0 -> SosScreen(
                                    onStartBroadcasting = { viewModel.startAdvertising(); viewModel.startDiscovery() },
                                    onBroadcastHelp = {
                                        fetchDeviceLocation(
                                            this@MainActivity,
                                            fusedLocationClient
                                        ) { loc -> viewModel.sendHelpMessage(loc) }
                                    },
                                    onToggleSiren = { isPlaying ->
                                        if (isPlaying) mediaPlayer?.start() else {
                                            mediaPlayer?.pause(); mediaPlayer?.seekTo(0)
                                        }
                                    }
                                )

                                1 -> NearbyControlScreen(
                                    devices = viewModel.discoveredDevices.values.toList(),
                                    myName = viewModel.myDeviceName,
                                    isConnected = viewModel.isScanning || viewModel.connectedEndpoints.isNotEmpty(),
                                    onStartConnection = {
                                        viewModel.isScanning = true
                                        viewModel.startAdvertising()
                                        viewModel.startDiscovery()
                                        val sIntent =
                                            Intent(this@MainActivity, EldenEleService::class.java)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(
                                            sIntent
                                        ) else startService(sIntent)
                                    },
                                    onDeviceSelected = { id -> selectedUserId = id },
                                    onStopScanning = {
                                        viewModel.stopAllConnections()
                                        stopService(
                                            Intent(
                                                this@MainActivity,
                                                EldenEleService::class.java
                                            )
                                        )
                                    }
                                )

                                2 -> ChatHistoryScreen(
                                    conversations = viewModel.conversations,
                                    contactNames = viewModel.contactNames,
                                    myUserId = viewModel.myUserId,
                                    onChatSelected = { id -> selectedUserId = id }
                                )

                                3 -> ProfileScreen(
                                    currentName = viewModel.userName,
                                    currentSurname = viewModel.userSurname,
                                    currentAge = viewModel.userAge,
                                    currentGender = viewModel.userGender,
                                    currentHealthNote = viewModel.userHealthNote,
                                    currentBloodType = viewModel.userBloodType,
                                    currentMeds = viewModel.userMedications,
                                    currentEmergencyContact = viewModel.userEmergencyContact,
                                    isBlackMode = isBlackMode,
                                    onBlackChange = { newValue ->
                                        isBlackMode = newValue
                                        viewModel.prefsManager.saveBlackMode(newValue)
                                    },
                                    onSave = { n, s, a, g, h, b, m, ec ->
                                        viewModel.updateUserData(
                                            n,
                                            s,
                                            a,
                                            g,
                                            h,
                                            b,
                                            m,
                                            ec
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
        private fun checkAndRequestPermissions() {
            val requiredPermissions = mutableListOf<String>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requiredPermissions.add(Manifest.permission.NEARBY_WIFI_DEVICES)
                requiredPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
            }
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
            val missing = requiredPermissions.filter {
                ContextCompat.checkSelfPermission(
                    this,
                    it
                ) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) requestPermissionLauncher.launch(missing.toTypedArray())
        }

        override fun onDestroy() {
            super.onDestroy()
            mediaPlayer?.release()
        }
    }