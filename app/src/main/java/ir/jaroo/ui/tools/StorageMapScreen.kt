package ir.jaroo.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.storage.TreemapLayout
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

private val mapColors = listOf(
    Color(0xFF1E88E5), Color(0xFF43A047), Color(0xFFFB8C00), Color(0xFF8E24AA),
    Color(0xFF00897B), Color(0xFFE53935), Color(0xFF3949AB), Color(0xFF6D4C41),
    Color(0xFF00ACC1), Color(0xFF7CB342), Color(0xFFF4511E), Color(0xFF5E35B1)
)

@Composable
fun StorageMapScreen(onBack: () -> Unit = {}) {
    val vm: StorageMapViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            Text("نقشهٔ حافظه", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }

        if (state.loading) {
            Text("در حال خواندن اسکن…", modifier = Modifier.padding(16.dp), fontSize = 13.sp)
            return@Column
        }
        state.message?.let {
            Text(
                it,
                modifier = Modifier.padding(16.dp),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        Text(
            "در کل ${state.totalBytes.formatBytesPrecise()}",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val density = LocalDensity.current
        val textSize = with(density) { 11.sp.toPx() }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val rects = TreemapLayout.layout(state.items, size.width, size.height)
            rects.forEachIndexed { index, rect ->
                val color = mapColors[index % mapColors.size]
                drawRect(
                    color = color,
                    topLeft = androidx.compose.ui.geometry.Offset(rect.x, rect.y),
                    size = androidx.compose.ui.geometry.Size(rect.width, rect.height)
                )
                if (rect.width > 70f && rect.height > 34f) {
                    drawIntoCanvas { canvas ->
                        val paint = android.graphics.Paint().apply {
                            this.color = android.graphics.Color.WHITE
                            this.textSize = textSize
                            isAntiAlias = true
                        }
                        canvas.nativeCanvas.drawText(
                            rect.item.label,
                            rect.x + 8f,
                            rect.y + textSize + 6f,
                            paint
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(state.items, key = { it.path }) { item ->
                val percent = if (state.totalBytes <= 0) 0 else {
                    (item.sizeBytes * 100 / state.totalBytes).toInt()
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            item.label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${item.sizeBytes.formatBytesPrecise()} · ${percent.toPersianDigits()}٪",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item { Spacer(Modifier.size(20.dp)) }
        }
    }
}
