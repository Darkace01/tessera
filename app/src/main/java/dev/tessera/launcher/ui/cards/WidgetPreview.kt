package dev.tessera.launcher.ui.cards

import android.appwidget.AppWidgetProviderInfo
import android.graphics.Bitmap
import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.touch.clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val TALLEST = 200.dp

@Composable
internal fun WidgetPreview(info: AppWidgetProviderInfo, name: String?, app: String, onAdd: () -> Unit) {
    val widgets = LocalContext.current.graph.widgets
    val live = remember(info) { widgets.previewView(info) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Column(Modifier.fillMaxWidth().padding(12.dp).clearAndSetSemantics {}, Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            if (live != null) LivePreview(live, info) else PicturePreview(info)
            if (name != null) Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.matchParentSize().clickable(onClickLabel = "Add", onClick = onAdd).semantics { contentDescription = "${name ?: app} widget" })
    }
}

@Composable
private fun LivePreview(view: View, info: AppWidgetProviderInfo) = BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.Center) {
    val widgets = LocalContext.current.graph.widgets
    val (across, down) = remember(info) { widgets.previewSize(info) }
    val width = across.dp
    val height = down.dp
    val scale = minOf(1f, maxWidth / width, TALLEST / height)
    Box(Modifier.size(width * scale, height * scale), Alignment.Center) {
        AndroidView({ view }, Modifier.requiredSize(width, height).graphicsLayer {
            scaleX = scale
            scaleY = scale
        })
    }
}

@Composable
private fun PicturePreview(info: AppWidgetProviderInfo) {
    val widgets = LocalContext.current.graph.widgets
    val picture by produceState<Bitmap?>(null, info) { value = withContext(Dispatchers.IO) { widgets.previewImage(info) } }
    val shown = picture
    if (shown == null) Box(Modifier.size(72.dp)) else Image(remember(shown) { shown.asImageBitmap() }, null, Modifier.heightIn(max = TALLEST), contentScale = ContentScale.Fit)
}
