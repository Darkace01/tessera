package dev.tessera.launcher.data

import dev.tessera.launcher.feeds.Article

private const val READ_LIMIT = 400
private const val SAVED_LIMIT = 60

fun LauncherState.addFeed(feed: FeedSource): LauncherState = if (feeds.any { it.url == feed.url }) this else copy(feeds = feeds + feed)

fun LauncherState.removeFeed(url: String): LauncherState = copy(feeds = feeds.filterNot { it.url == url })

fun LauncherState.markArticleRead(id: String): LauncherState = if (id in readArticles) this else copy(readArticles = (readArticles + id).takeLast(READ_LIMIT))

fun LauncherState.toggleArticle(article: Article): LauncherState =
    copy(savedArticles = if (savedArticles.any { it.id == article.id }) savedArticles.filterNot { it.id == article.id } else (listOf(article) + savedArticles).take(SAVED_LIMIT))

fun LauncherState.saveLook(look: Look): LauncherState = copy(looks = looks.filterNot { it.name == look.name } + look)
