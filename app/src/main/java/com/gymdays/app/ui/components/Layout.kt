package com.gymdays.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gymdays.app.ui.theme.Spacing
import com.gymdays.app.ui.theme.WindowClass
import com.gymdays.app.ui.theme.rememberWindowClass

/** Widest a screen's content grows; wider windows get side margins instead of stretched rows. */
val ReadableWidth: Dp = 840.dp

/** 16 dp on phones, 24 dp from 600 dp wide. */
@Composable
fun screenGutter(): Dp = if (rememberWindowClass() == WindowClass.Compact) Spacing.md else Spacing.lg

/** Centers [content] and caps it at [ReadableWidth]. For list screens that bring their own `LazyColumn`. */
@Composable
fun ReadableWidth(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = ReadableWidth).fillMaxSize(), content = content)
    }
}

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(top = Spacing.lg, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        action?.invoke()
    }
}

/** Title, gutter and capped width around a screen body. Screens that scroll a list use [ReadableWidth] + [ScreenHeader] instead. */
@Composable
fun ScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ReadableWidth(modifier) {
        Column(Modifier.fillMaxSize().padding(horizontal = screenGutter())) {
            ScreenHeader(title, action = action)
            content()
        }
    }
}

/** Like [ScreenScaffold] but the whole page (header included) scrolls; for form-style screens. */
@Composable
fun ScrollingScreen(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ReadableWidth(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = screenGutter())
                .padding(bottom = Spacing.lg),
        ) {
            ScreenHeader(title, action = action)
            content()
        }
    }
}

@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier.padding(top = Spacing.lg, bottom = Spacing.sm).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Rounded container: tight (8 dp) between its rows, 16 dp inside. Clickable when [onClick] is given. */
@Composable
fun GroupCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm), content = content)
    }
    if (onClick == null) {
        Surface(modifier, shape = MaterialTheme.shapes.large, color = containerColor, content = body)
    } else {
        Surface(onClick, modifier, shape = MaterialTheme.shapes.large, color = containerColor, content = body)
    }
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    GroupCard(modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Start)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action?.invoke()
    }
}
