package dev.tessera.launcher.ui.feeds

import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.FeedSource
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.addFeed
import dev.tessera.launcher.data.markArticleRead
import dev.tessera.launcher.data.removeFeed
import dev.tessera.launcher.data.toggleArticle
import dev.tessera.launcher.feeds.Article
import dev.tessera.launcher.feeds.suggestedFeeds
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.cards.CardSurface
import dev.tessera.launcher.ui.cards.CardTitle
import dev.tessera.launcher.ui.cards.Quiet
import dev.tessera.launcher.ui.settings.FullPane
import dev.tessera.launcher.ui.touch.Button
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.clickable
import kotlinx.coroutines.launch

private const val SAVED = "saved"
private val images = Regex("<(img|script|style|iframe|video|figure)\\b[^>]*>|</(img|script|style|iframe|video|figure)>", RegexOption.IGNORE_CASE)

private fun Article.byline(): String = if (time <= 0) source else "$source, ${DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)}"

@Composable
fun FeedCard(state: LauncherState, onOpen: () -> Unit) {
    val graph = LocalContext.current.graph
    val news by graph.feeds.news.collectAsStateWithLifecycle()
    LifecycleResumeEffect(state.feeds) {
        val job = graph.scope.launch { if (state.feeds.isNotEmpty()) graph.feeds.refresh(state.feeds) }
        onPauseOrDispose { job.cancel() }
    }
    val urls = state.feeds.map { it.url }
    val articles = news.articles.filter { it.feed in urls }
    CardSurface(onClick = onOpen) {
        CardTitle("News", null)
        when {
            state.feeds.isEmpty() -> Quiet("Tap to follow websites and read them here.")
            articles.isEmpty() -> Quiet("Nothing to read yet.")
            else -> (articles.filter { it.id !in state.readArticles }.ifEmpty { articles }).take(3).forEach { article ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(article.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Quiet(article.byline())
                    }
                    Thumbnail(article.image, 48)
                }
            }
        }
    }
}

@Composable
fun FeedScreen(state: LauncherState, onBack: () -> Unit) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val scope = rememberCoroutineScope()
    val news by graph.feeds.news.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var reading by rememberSaveable { mutableStateOf<String?>(null) }
    var managing by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    suspend fun load(force: Boolean) {
        loading = true
        val worked = try {
            graph.feeds.refresh(state.feeds, force)
        } finally {
            loading = false
        }
        if (!worked && force) actions.message("Some feeds couldn't be loaded")
    }
    LaunchedEffect(state.feeds) { if (state.feeds.isNotEmpty()) load(false) }
    val article = reading?.let { id -> state.savedArticles.firstOrNull { it.id == id } ?: news.articles.firstOrNull { it.id == id } }
    BackHandler(article != null) { reading = null }
    if (article != null) {
        Reader(article, state, { reading = null })
        return
    }
    val urls = state.feeds.map { it.url }
    val current = news.articles.filter { it.feed in urls }
    val shown = when (filter) {
        null -> current
        SAVED -> state.savedArticles
        else -> current.filter { it.feed == filter }
    }
    FullPane("News", onBack, { IconButton({ managing = true }) { Icon(Icons.Rounded.Settings, "Manage feeds") } }) {
        if (state.feeds.isEmpty() && state.savedArticles.isEmpty()) {
            Column(Modifier.padding(horizontal = 22.dp), Arrangement.spacedBy(12.dp)) {
                Text("Follow any website that has a feed. No account needed, and only the sites you add are contacted.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button({ managing = true }) { Text("Add a feed") }
            }
        } else {
            val unread = remember(current, state.readArticles) { current.filter { it.id !in state.readArticles }.groupingBy { it.feed }.eachCount() }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                val all = unread.values.sum()
                FilterChip(filter == null, { filter = null }, { Text(if (all > 0) "All $all" else "All") })
                state.feeds.forEach { feed -> FilterChip(filter == feed.url, { filter = feed.url }, { Text(unread[feed.url]?.let { "${feed.title} $it" } ?: feed.title) }) }
                if (state.savedArticles.isNotEmpty()) FilterChip(filter == SAVED, { filter = SAVED }, { Text("Saved") })
            }
            PullToRefreshBox(loading, { scope.launch { load(true) } }, Modifier.weight(1f)) {
                LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (shown.isEmpty()) item { Text(if (loading) "Loading" else "Nothing here yet. Pull down to refresh.", Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(shown, key = { it.id }) { item ->
                        ArticleRow(item, item.id in state.readArticles, state.savedArticles.any { it.id == item.id }, { actions.edit { it.toggleArticle(item) } }) {
                            actions.edit { it.markArticleRead(item.id) }
                            reading = item.id
                        }
                    }
                }
            }
        }
    }
    if (managing) FeedDialog(state) { managing = false }
}

@Composable
private fun ArticleRow(article: Article, read: Boolean, saved: Boolean, onSave: () -> Unit, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onOpen)
            .semantics { stateDescription = if (read) "Read" else "Unread" }.padding(start = 14.dp, top = 12.dp, bottom = 12.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        if (!read) Box(Modifier.padding(top = 7.dp).size(7.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            Text(article.title, fontWeight = if (read) FontWeight.Normal else FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis, color = if (read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            if (article.summary.isNotBlank() && article.summary != article.title) Text(article.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(article.byline(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Thumbnail(article.image, 60)
        IconButton(onSave, Modifier.size(40.dp)) {
            Icon(if (saved) Icons.Rounded.Star else Icons.Rounded.StarOutline, if (saved) "Remove from saved" else "Save article", Modifier.size(20.dp), tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Thumbnail(url: String?, size: Int) {
    if (url == null) return
    val feeds = LocalContext.current.graph.feeds
    val picture by produceState(feeds.shownPicture(url), url) { value = feeds.picture(url) }
    picture?.let { Image(remember(it) { it.asImageBitmap() }, null, Modifier.size(size.dp).clip(MaterialTheme.shapes.small), contentScale = ContentScale.Crop) }
}

@Composable
private fun Reader(article: Article, state: LauncherState, onBack: () -> Unit) {
    val actions = LocalActions.current
    val feeds = LocalContext.current.graph.feeds
    val saved = state.savedArticles.any { it.id == article.id }
    val primary = MaterialTheme.colorScheme.primary
    val body = remember(article.id, primary) {
        runCatching { AnnotatedString.fromHtml(article.html.replace(images, ""), TextLinkStyles(SpanStyle(color = primary))) }.getOrElse { AnnotatedString(article.summary) }
    }
    FullPane(article.source, onBack, {
        IconButton({ actions.edit { it.toggleArticle(article) } }) { Icon(if (saved) Icons.Rounded.Star else Icons.Rounded.StarOutline, if (saved) "Remove from saved" else "Save article") }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 40.dp), Arrangement.spacedBy(14.dp)) {
            Text(article.title, style = MaterialTheme.typography.headlineSmall)
            Quiet(article.byline())
            article.image?.let { url ->
                val picture by produceState(feeds.shownPicture(url), url) { value = feeds.picture(url) }
                picture?.let { Image(remember(it) { it.asImageBitmap() }, null, Modifier.fillMaxWidth().heightIn(max = 260.dp).clip(MaterialTheme.shapes.large), contentScale = ContentScale.Crop) }
            }
            SelectionContainer { Text(body, fontSize = 17.sp, lineHeight = 26.sp) }
            if (article.link.isNotEmpty()) Button({ actions.open(Intent(Intent.ACTION_VIEW, Uri.parse(article.link))) }) { Text("Open on the website") }
        }
    }
}

@Composable
private fun FeedDialog(state: LauncherState, onDismiss: () -> Unit) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val scope = rememberCoroutineScope()
    val field = rememberTextFieldState()
    var problem by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    fun add() {
        if (searching || field.text.isBlank()) return
        searching = true
        problem = null
        scope.launch {
            val found: FeedSource? = graph.feeds.find(field.text.toString())
            searching = false
            if (found == null) {
                problem = "No feed found at that address."
            } else {
                actions.edit { it.addFeed(found) }
                field.clearText()
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your feeds") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                state.feeds.forEach { feed ->
                    ActionRow(feed.title, Icons.Rounded.RssFeed) {
                        IconButton({ actions.edit { it.removeFeed(feed.url) } }) { Icon(Icons.Rounded.Close, "Remove ${feed.title}", tint = MaterialTheme.colorScheme.error) }
                    }
                }
                OutlinedTextField(
                    field,
                    Modifier.fillMaxWidth(),
                    label = { Text("Website or feed address") },
                    isError = problem != null,
                    supportingText = problem?.let { { Text(it) } },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    onKeyboardAction = { add() },
                )
                val rest = suggestedFeeds.filter { feed -> state.feeds.none { it.url == feed.url } }
                if (rest.isNotEmpty()) {
                    Text("Or try", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { rest.forEach { feed -> AssistChip({ actions.edit { it.addFeed(feed) } }, { Text(feed.title) }) } }
                }
            }
        },
        confirmButton = { TextButton({ if (field.text.isBlank()) onDismiss() else add() }, enabled = !searching) { Text(if (searching) "Looking" else if (field.text.isBlank()) "Finish" else "Add feed") } },
        dismissButton = { if (field.text.isNotBlank()) TextButton(onDismiss) { Text("Close") } },
    )
}
