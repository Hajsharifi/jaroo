package ir.jaroo.ui.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import ir.jaroo.photo.OcrLanguage

@Composable
fun OcrScreen(onBack: () -> Unit = {}) {
    val vm: OcrViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::attachImage)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            Text("OCR فارسی و انگلیسی", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "عکس با کیفیت بالاتر خوانده می‌شود، خاکستری و کنتراست می‌گیرد و " +
                        "در حالت «دقت بالا» به چهار بخش تقسیم می‌شود. متن فارسی و " +
                        "انگلیسی هر دو پشتیبانی می‌شوند.",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                OutlinedButton(
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    }
                ) { Text("انتخاب عکس") }
            }
        }

        state.imageBytes?.let { bytes ->
            AsyncImage(
                model = bytes,
                contentDescription = "تصویر OCR",
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Fit
            )
        }

        Text("زبان", fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = state.language == OcrLanguage.AUTO,
                onClick = { vm.setLanguage(OcrLanguage.AUTO) },
                label = { Text("خودکار", fontSize = 11.sp) }
            )
            FilterChip(
                selected = state.language == OcrLanguage.PERSIAN,
                onClick = { vm.setLanguage(OcrLanguage.PERSIAN) },
                label = { Text("فارسی", fontSize = 11.sp) }
            )
            FilterChip(
                selected = state.language == OcrLanguage.ENGLISH,
                onClick = { vm.setLanguage(OcrLanguage.ENGLISH) },
                label = { Text("انگلیسی", fontSize = 11.sp) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("دقت بالا", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(
                    "عکس به ۴ بخش تقسیم می‌شود؛ کندتر ولی برای متن ریز بهتر است.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = state.highAccuracy,
                onCheckedChange = vm::setHighAccuracy
            )
        }

        if (state.running) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = {}, enabled = false, modifier = Modifier.weight(1f)) {
                    Text(state.progress ?: "در حال خواندن…")
                }
                OutlinedButton(onClick = vm::stop) { Text("توقف") }
            }
        } else {
            Button(
                onClick = vm::run,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.imageBytes != null
            ) { Text("استخراج متن") }
        }

        state.modelName?.let {
            Text(
                "مدل: $it",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        state.message?.let {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Text(
                    it,
                    modifier = Modifier.padding(12.dp),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        if (state.result.isNotBlank() || state.running) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "متن استخراج‌شده (قابل ویرایش)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val clipboard = context.getSystemService(
                                    Context.CLIPBOARD_SERVICE
                                ) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("Jaroo OCR", state.result)
                                )
                            }
                        ) { Text("کپی", fontSize = 11.sp) }
                    }
                    Spacer(Modifier.size(6.dp))
                    OutlinedTextField(
                        value = state.result,
                        onValueChange = vm::onResultChange,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 6,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = 13.sp,
                            lineHeight = 22.sp
                        )
                    )
                }
            }
        }

        Text(
            "برای OCR واقعی و سریع، Tesseract با مدل‌های fas/eng لازم است. " +
                "این کتابخانه در محیط آفلاین در دسترس نبود؛ نسخهٔ فعلی از مدل vision " +
                "استفاده می‌کند و ممکن است خطا کند.",
            fontSize = 10.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.size(20.dp))
    }
}
