package com.example.eldenele.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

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
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}