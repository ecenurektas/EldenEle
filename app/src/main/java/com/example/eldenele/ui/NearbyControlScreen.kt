package com.example.eldenele.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.eldenele.models.DeviceInfo

@Composable
fun NearbyControlScreen(
    devices: List<DeviceInfo>,
    myName: String,
    isConnected: Boolean,
    onStartConnection: () -> Unit,
    onDeviceSelected: (String) -> Unit,
    onStopScanning: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        Text("Cihaz: $myName", style = MaterialTheme.typography.titleMedium, color = Color.Gray)

        Button(
            onClick = onStartConnection,
            enabled = !isConnected,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = Color.Gray
            )
        ) {
            Text("AĞA BAĞLAN", color = Color.White, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onStopScanning,
            enabled = isConnected || devices.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Red,
                disabledContainerColor = Color.Gray.copy(alpha = 0.5f)
            )
        ) {
            Text("BAĞLANTIYI KES", color = Color.White, fontWeight = FontWeight.Bold)
        }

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