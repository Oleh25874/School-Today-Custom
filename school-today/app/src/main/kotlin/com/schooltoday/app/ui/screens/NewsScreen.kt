package com.schooltoday.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.RemoteImage
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.HomeViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

private val NewsListDateFormat =
    DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("uk"))

private val NewsDetailDateFormat =
    DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.forLanguageTag("uk"))

private val UrlRegex = Regex("""https?://[^\s)\]>]+""")

@Composable
fun NewsScreen(
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedNews by remember { mutableStateOf<NewsItem?>(null) }

    val currentDetail = selectedNews
    if (currentDetail != null) {
        BackHandler { selectedNews = null }
        NewsDetailView(
            news = currentDetail,
            onBack = { selectedNews = null },
            modifier = modifier,
        )
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (onBack != null) {
            DetailTopBar(
                title = stringResource(R.string.home_tab_news),
                onBack = onBack,
            )
        } else {
            ScreenHeader(
                title = stringResource(R.string.home_tab_news),
                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = Spacing.screenHorizontal,
                    end = Spacing.screenHorizontal,
                    top = Spacing.sm,
                    bottom = Spacing.screenBottom,
                ),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (!state.isSignedIn) {
                AppCard(
                    contentPadding = PaddingValues(AppSpacing.lg),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                        Text(
                            text = stringResource(R.string.error_session_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = onSignIn) {
                            Text(stringResource(R.string.action_sign_in))
                        }
                    }
                }
            } else if (state.news.isEmpty()) {
                AppCard(
                    contentPadding = PaddingValues(AppSpacing.lg),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(
                            text = stringResource(R.string.home_news_empty_signed_in),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    items(
                        items = state.news,
                        key = { item: NewsItem -> "news-${item.id}" },
                        contentType = { "news" },
                    ) { item ->
                        NewsCard(
                            news = item,
                            onClick = { selectedNews = item },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsCard(
    news: NewsItem,
    onClick: () -> Unit,
) {
    val spec = LocalAppDesignSpec.current
    val meta = listOfNotNull(
        news.published?.format(NewsListDateFormat),
        news.author.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    val previewParagraph = remember(news.message) {
        news.message.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
    }

    AppCard(
        onClick = onClick,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            if (news.imageUrls.isNotEmpty()) {
                RemoteImage(
                    url = news.imageUrls.first(),
                    contentDescription = news.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(spec.controlRadius)),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = news.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (news.isNew) {
                    StatusChip(
                        text = stringResource(R.string.news_new_chip),
                        tone = ChipTone.Info,
                    )
                }
            }

            if (previewParagraph.isNotBlank()) {
                Text(
                    text = previewParagraph,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.news_read_more),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun NewsDetailView(
    news: NewsItem,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalAppDesignSpec.current
    val paragraphs = remember(news.message) {
        news.message
            .split(Regex("\n{2,}"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
    val metaLine = remember(news.published, news.author) {
        listOfNotNull(
            news.published?.format(NewsDetailDateFormat),
            news.author.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
    }

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.news_detail_title),
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = Spacing.screenHorizontal,
                    end = Spacing.screenHorizontal,
                    top = Spacing.sm,
                    bottom = Spacing.screenBottom,
                ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Text(
                text = news.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )

            if (metaLine.isNotEmpty()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (news.imageUrls.isNotEmpty()) {
                NewsImageGallery(
                    urls = news.imageUrls,
                    title = news.title,
                    cornerRadius = spec.cardRadius,
                )
            }

            paragraphs.forEach { paragraph ->
                StructuredParagraph(text = paragraph)
            }

            Spacer(modifier = Modifier.height(AppSpacing.lg))
        }
    }
}

@Composable
private fun NewsImageGallery(
    urls: List<String>,
    title: String,
    cornerRadius: androidx.compose.ui.unit.Dp,
) {
    val pagerState = rememberPagerState(pageCount = { urls.size })
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius)),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            RemoteImage(
                url = urls[page],
                contentDescription = title,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            )
        }

        if (urls.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = AppSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(urls.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .size(if (active) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) Color.White else Color.White.copy(alpha = 0.5f),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun StructuredParagraph(text: String) {
    val linkColor = MaterialTheme.colorScheme.primary
    val annotated = remember(text, linkColor) {
        buildAnnotatedString {
            append(text)
            UrlRegex.findAll(text).forEach { match ->
                addLink(
                    url = LinkAnnotation.Url(
                        url = match.value,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ),
                    ),
                    start = match.range.first,
                    end = match.range.last + 1,
                )
            }
        }
    }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
}
