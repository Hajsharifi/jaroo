package ir.jaroo.ui.lock

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.jaroo.data.repo.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

/**
 * Gates the app behind the user's PIN when one is set.
 *
 * Deliberately simple: a 4-digit PIN deters casual snooping. If the PIN is
 * forgotten the user must clear the app's data, so the settings screen warns
 * about that before enabling it.
 */
@Composable
fun PinGate(content: @Composable () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var locked by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(Unit) {
        locked = runCatching {
            SettingsRepository(context).appPinEnabled.first()
        }.getOrDefault(false)
    }

    when (locked) {
        null -> androidx.compose.foundation.layout.Box(Modifier.fillMaxSize())
        true -> LockScreen(context = context, onUnlocked = { locked = false })
        else -> content()
    }
}

@Composable
private fun LockScreen(context: Context, onUnlocked: () -> Unit) {
    val settings = remember { SettingsRepository(context) }
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("جارو", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.size(4.dp))
        Text(
            "پین برنامه را وارد کن",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) { index ->
                val filled = index < pin.length
                Text(
                    if (filled) "●" else "○",
                    fontSize = 28.sp,
                    color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(Modifier.size(8.dp))
        if (error) {
            Text("پین اشتباه است", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.size(12.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.widthIn(max = 260.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp)
        ) {
            items(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9")) { digit ->
                KeyButton(digit) { if (pin.length < 4) pin += digit }
            }
            item(span = { GridItemSpan(1) }) {}
            item(span = { GridItemSpan(1) }) {
                KeyButton("0") { if (pin.length < 4) pin += "0" }
            }
            item(span = { GridItemSpan(1) }) {
                TextButton(onClick = { pin = pin.dropLast(1); error = false }) {
                    Text("⌫", fontSize = 20.sp)
                }
            }
        }

        Spacer(Modifier.size(16.dp))
        Button(
            onClick = {
                if (busy || pin.length != 4) return@Button
                busy = true
                scope.launch {
                    val ok = runCatching { settings.verifyAppPin(pin) }.getOrDefault(false)
                    busy = false
                    if (ok) {
                        onUnlocked()
                    } else {
                        error = true
                        pin = ""
                    }
                }
            },
            enabled = pin.length == 4 && !busy
        ) {
            Text("ورود")
        }

        Text(
            "اگر پین را فراموش کنی، باید دادهٔ برنامه را پاک کنی.",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp)
        )
    }
}

@Composable
private fun KeyButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(label, fontSize = 22.sp, fontWeight = FontWeight.Medium)
    }
}
