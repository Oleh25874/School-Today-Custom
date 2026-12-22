package com.schooltoday.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.schooltoday.app.ui.theme.AppDesignStyle
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec

/**
 * Уніфікований Scaffold застосунку:
 * - для CLASSIC і EDITORIAL малює рівний фон `spec.backgroundColor`;
 * - для LIQUID_GLASS малює під контентом 2–3 м'які радіальні сфери розсіяного сяйва.
 */
@Composable
fun AppScaffold(
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val spec = LocalAppDesignSpec.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(spec.backgroundColor),
    ) {
        if (spec.ambientGlowColors.isNotEmpty()) {
            val c1 = spec.ambientGlowColors[0]
            val c2 = spec.ambientGlowColors.getOrElse(1) { c1 }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val r1 = size.width * 0.85f
                        val r2 = size.width * 0.75f
                        val center1 = Offset(size.width * 0.15f, size.height * 0.14f)
                        val center2 = Offset(size.width * 0.88f, size.height * 0.45f)
                        val center3 = Offset(size.width * 0.35f, size.height * 0.85f)
                        val brush1 = Brush.radialGradient(
                            colors = listOf(c1, c1.copy(alpha = c1.alpha * 0.42f), Color.Transparent),
                            center = center1,
                            radius = r1,
                        )
                        val brush2 = Brush.radialGradient(
                            colors = listOf(c2, c2.copy(alpha = c2.alpha * 0.42f), Color.Transparent),
                            center = center2,
                            radius = r2,
                        )
                        val brush3 = Brush.radialGradient(
                            colors = listOf(c1.copy(alpha = c1.alpha * 0.8f), Color.Transparent),
                            center = center3,
                            radius = r2,
                        )
                        onDrawBehind {
                            drawCircle(brush = brush1, radius = r1, center = center1)
                            drawCircle(brush = brush2, radius = r2, center = center2)
                            drawCircle(brush = brush3, radius = r2, center = center3)
                        }
                    },
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = spec.textPrimary,
            snackbarHost = snackbarHost,
            bottomBar = bottomBar,
            content = content,
        )
    }
}

/**
 * Уніфікована картка, що автоматично підлаштовується під активну дизайн-систему:
 * - CLASSIC: рівна поверхня Material 3 + мінімальний контур;
 * - EDITORIAL: чітка рамка 1.dp, гостріший радіус 8.dp;
 * - LIQUID_GLASS: напівпрозора скляна поверхня, радіус 22.dp і градієнтний світловий блік по гранях.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    useNestedSurface: Boolean = false,
    containerColor: Color? = null,
    radius: Dp? = null,
    borderOverride: BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(AppSpacing.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val spec = LocalAppDesignSpec.current
    val cardRadius = radius ?: spec.cardRadius
    val shape = RoundedCornerShape(cardRadius)
    val bg = containerColor ?: if (useNestedSurface) spec.surfaceNestedColor else spec.surfaceColor

    val borderMod = when {
        borderOverride != null -> Modifier.border(borderOverride, shape)
        spec.borderBrush != null -> Modifier.border(spec.borderWidth, spec.borderBrush, shape)
        else -> Modifier.border(spec.borderWidth, spec.borderColor, shape)
    }

    val clickMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Surface(
        color = bg,
        contentColor = spec.textPrimary,
        shape = shape,
        modifier = modifier
            .clip(shape)
            .liquidGlassSurface(
                enabled = spec.style == AppDesignStyle.LIQUID_GLASS,
                cornerRadius = cardRadius,
                isDark = spec.isDark,
            )
            .then(borderMod)
            .then(clickMod),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Нижня навігація, адаптована до активного стилю:
 * для LIQUID_GLASS — плаваюча капсула, для EDITORIAL — чіткий 1.dp розділювач.
 */
@Composable
fun AppNavigationBar(
    content: @Composable RowScope.() -> Unit,
) {
    val spec = LocalAppDesignSpec.current
    if (spec.floatingNavBar) {
        val capsuleShape = RoundedCornerShape(28.dp)
        val borderMod = if (spec.borderBrush != null) {
            Modifier.border(spec.borderWidth, spec.borderBrush, capsuleShape)
        } else {
            Modifier.border(spec.borderWidth, spec.borderColor, capsuleShape)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
        ) {
            Surface(
                color = spec.surfaceColor,
                contentColor = spec.textPrimary,
                shape = capsuleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(capsuleShape)
                    .liquidGlassSurface(
                        enabled = true,
                        cornerRadius = 28.dp,
                        isDark = spec.isDark,
                    )
                    .then(borderMod),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.xs, vertical = AppSpacing.xs),
                    content = content,
                )
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (spec.style == com.schooltoday.app.ui.theme.AppDesignStyle.EDITORIAL) {
                HorizontalDivider(thickness = spec.borderWidth, color = spec.borderColor)
            }
            NavigationBar(
                containerColor = if (spec.style == com.schooltoday.app.ui.theme.AppDesignStyle.EDITORIAL) {
                    spec.surfaceColor
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                content = content,
            )
        }
    }
}
