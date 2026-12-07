package ir.jaroo.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Page(val emoji: String, val title: String, val body: String)

private val pages = listOf(
    Page(
        emoji = "🔒",
        title = "همه‌چیز روی گوشی خودت",
        body = "جارو هیچ فایلی را آپلود نمی‌کند و به اینترنت وصل نمی‌شود. " +
            "فقط دانلود مدل هوش مصنوعی از اینترنت استفاده می‌کند — اگر خودت بخواهی."
    ),
    Page(
        emoji = "🧹",
        title = "هیچ‌چیز خودکار حذف نمی‌شود",
        body = "جارو فایل‌ها را پیدا می‌کند و پیشنهاد می‌دهد. حذف فقط وقتی انجام می‌شود که " +
            "خودت انتخاب کنی و تأیید کنی. هر چیزی که پاک شود اول به سبد بازیافت می‌رود و " +
            "تا خالی نکردن سبد، قابل بازگردانی است."
    ),
    Page(
        emoji = "🧠",
        title = "یک دستیار واقعی",
        body = "می‌توانی دربارهٔ حافظهٔ گوشی بپرسی («چی بیشترین فضا رو گرفته؟») یا هر سؤال " +
            "دیگری. مدل روی خود گوشی اجرا می‌شود و جواب‌ها از دادهٔ همان اسکن می‌آید. " +
            "برای اسکن، دسترسی «همهٔ فایل‌ها» لازم است."
    )
)

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val page = pages[step]
    val last = step == pages.lastIndex

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Text(
                        "جارو",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(page.emoji, fontSize = 52.sp)
            }

            Spacer(Modifier.height(28.dp))

            Text(
                page.title,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(Modifier.height(14.dp))

            Text(
                page.body,
                fontSize = 15.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.weight(1f))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pages.indices.forEach { index ->
                    Box(
                        modifier = Modifier
                            .size(width = if (index == step) 22.dp else 8.dp, height = 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == step) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = { if (last) onDone() else step++ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (last) "شروع" else "بعدی", fontSize = 15.sp)
            }

            if (!last) {
                TextButton(onClick = onDone) {
                    Text("رد کردن", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
