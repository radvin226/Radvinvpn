package com.radvin.vpn

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.ByteArrayInputStream
import java.util.concurrent.Executors

private val Night = Color(0xFF090611)
private val Purple = Color(0xFF9B4DFF)
private val Muted = Color(0xFFAAA3B8)

class MainActivity : ComponentActivity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var backend: GoBackend
    private val tunnel = AppTunnel()
    private var config: Config? = null

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) startTunnel()
        else updateUi("مجوز VPN داده نشد.", false)
    }

    private fun updateUi(message: String, connected: Boolean) {
        runOnUiThread { RadvinState.message = message; RadvinState.connected = connected }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        backend = GoBackend(this)
        setContent {
            RadvinVpnScreen(
                onConnect = { raw ->
                    try {
                        if (raw.isBlank()) {
                            RadvinState.message = "ابتدا تنظیمات WireGuard را وارد کن."
                        } else {
                            config = Config.parse(ByteArrayInputStream(raw.toByteArray(Charsets.UTF_8)))
                            val permissionIntent = VpnService.prepare(this)
                            if (permissionIntent != null) vpnPermission.launch(permissionIntent)
                            else startTunnel()
                        }
                    } catch (e: Exception) {
                        RadvinState.message = "تنظیمات نامعتبر است: ${e.message ?: "خطای ناشناخته"}"
                    }
                },
                onDisconnect = { stopTunnel() }
            )
        }
    }

    private fun startTunnel() {
        val parsed = config ?: return
        RadvinState.message = "در حال برقراری تونل..."
        executor.execute {
            try {
                backend.setState(tunnel, Tunnel.State.UP, parsed)
                updateUi("تونل WireGuard فعال است.", true)
            } catch (e: Exception) {
                updateUi("اتصال ناموفق: ${e.message ?: "خطای سرور یا تنظیمات"}", false)
            }
        }
    }

    private fun stopTunnel() {
        RadvinState.message = "در حال قطع اتصال..."
        executor.execute {
            try {
                backend.setState(tunnel, Tunnel.State.DOWN, null)
                updateUi("اتصال قطع شد.", false)
            } catch (e: Exception) {
                updateUi("خطا در قطع اتصال: ${e.message}", false)
            }
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}

private object RadvinState {
    var connected by mutableStateOf(false)
    var message by mutableStateOf("برای شروع، تنظیمات سرور WireGuard را وارد کن.")
}

private class AppTunnel : Tunnel {
    override fun getName() = "radvin"
    override fun onStateChange(newState: Tunnel.State) {
        RadvinState.connected = newState == Tunnel.State.UP
    }
}

@Composable
private fun RadvinVpnScreen(onConnect: (String) -> Unit, onDisconnect: () -> Unit) {
    var configText by remember { mutableStateOf("") }
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Purple, background = Night, surface = Color(0xFF171122)
    )) {
        Column(
            modifier = Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF1A0D2B), Night)))
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Box(
                modifier = Modifier.size(82.dp).background(
                    Brush.linearGradient(listOf(Purple, Color(0xFF4A1B8C))), CircleShape
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Shield, null, tint = Color.White, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("RADVIN VPN", fontSize = 27.sp, fontWeight = FontWeight.Black, color = Color.White)
            Text("اتصال امن با WireGuard", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(30.dp))
            Box(
                modifier = Modifier.size(148.dp).background(Color(0xFF211332), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Lock, null, tint = Purple, modifier = Modifier.size(68.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                if (RadvinState.connected) "متصل" else "قطع اتصال",
                color = if (RadvinState.connected) Color(0xFF72E6A1) else Color.White,
                fontSize = 21.sp, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(RadvinState.message, color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(22.dp))
            OutlinedTextField(
                value = configText,
                onValueChange = { configText = it },
                modifier = Modifier.fillMaxWidth().height(210.dp),
                label = { Text("تنظیمات WireGuard") },
                placeholder = { Text("[Interface]\nPrivateKey = ...\nAddress = ...\n\n[Peer]\nPublicKey = ...\nEndpoint = ...") },
                minLines = 7,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Purple,
                    unfocusedBorderColor = Color(0xFF59466E)
                )
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onConnect(configText) },
                enabled = !RadvinState.connected,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Purple)
            ) { Text("اتصال", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onDisconnect,
                enabled = RadvinState.connected,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("قطع اتصال") }
            Spacer(Modifier.height(20.dp))
            Text(
                "تنظیمات شامل کلید خصوصی است؛ آن را در مخزن عمومی یا برای دیگران ارسال نکن.",
                color = Color(0xFFFFC66D), fontSize = 11.sp
            )
            Spacer(Modifier.height(18.dp))
            Text("RADVIN VPN • 1.0.0", color = Color(0xFF756B83), fontSize = 11.sp)
        }
    }
}
