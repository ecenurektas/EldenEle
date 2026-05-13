package com.example.eldenele.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.eldenele.models.ConnectionStatus
import com.example.eldenele.models.MessageData

@Composable
fun ChatHistoryScreen(
    conversations: Map<String, List<MessageData>>,
    contactNames: Map<String, String>,
    myUserId: String,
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
                        colors = CardDefaults.cardColors(containerColor = if (uid == "ALL") MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            val displayName = when {
                                uid == "ALL" -> "ACİL DURUM YAYINLARI"
                                !contactNames[uid].isNullOrBlank() -> contactNames[uid]!!
                                else -> "Bilinmeyen Cihaz ($uid)"
                            }

                            Text(
                                text = displayName,
                                fontWeight = FontWeight.Bold,
                                color = if (uid == "ALL") MaterialTheme.colorScheme.onErrorContainer else Color.Unspecified
                            )

                            val unreadCount = conversations[uid]?.count { !it.isRead && it.senderId != myUserId } ?: 0
                            if (unreadCount > 0) {
                                Badge(containerColor = Color.Red) { Text("!", color = Color.White) }
                            }
                        }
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
            Button(onClick = { focusManager.clearFocus(); onBackClick() }) { Text("< Geri") }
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
                                    Text(
                                        msg.senderName,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }

                                val context = LocalContext.current
                                val hasValidCoordinates = msg.content.contains("KONUM: ") &&
                                        msg.content.substringAfter("KONUM: ").contains(",") &&
                                        !msg.content.contains("KONUM_YOK") &&
                                        !msg.content.contains("Bulunamadı")

                                if (hasValidCoordinates) {
                                    val parts = msg.content.split("KONUM: ")
                                    val textPart = parts[0]
                                    val locationPart = parts[1].trim()

                                    Text(text = textPart)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            val uri =
                                                "geo:$locationPart?q=$locationPart(Acil Çağrı: ${msg.senderName})".toUri()
                                            val intent = Intent(Intent.ACTION_VIEW, uri)
                                            context.startActivity(intent)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(
                                                0xFF006400
                                            )
                                        ),
                                        modifier = Modifier.height(36.dp),
                                        contentPadding = PaddingValues(
                                            horizontal = 12.dp,
                                            vertical = 0.dp
                                        )
                                    ) {
                                        Icon(
                                            Icons.Default.Place,
                                            contentDescription = "Konum",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "Haritada Aç",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                } else {
                                    Text(text = msg.content)
                                }
                                if (isMe) {
                                    val statusText = when {
                                        msg.isRead -> "Okundu ✓"
                                        msg.isSent -> "İletildi ✓"
                                        else -> "Ağda Bekliyor ◔"
                                    }
                                    val statusColor = when {
                                        msg.isRead -> Color(0xFF7BC27B)
                                        msg.isSent -> Color(0xFF4F854F)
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
                        Text(
                            "Güvenli Bağlantı Kuruluyor...",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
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