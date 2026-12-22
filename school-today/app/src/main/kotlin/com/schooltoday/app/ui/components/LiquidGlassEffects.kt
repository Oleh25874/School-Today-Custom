package com.schooltoday.app.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp

/**
 * AGSL-шейдер поверхні Liquid Glass (Android 13+):
 * малює діагональний скляний відблиск на поверхні, внутрішній спекулярний обід
 * (Fresnel rim) та ледь помітну хроматичну дисперсію по краю, як у справжньому склі.
 */
private const val LIQUID_GLASS_AGSL = """
    uniform float2 uSize;
    uniform float uRadius;
    uniform float uIsDark;

    float sdRoundBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + r;
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = uSize * 0.5;
        float2 p = fragCoord - halfSize;
        float d = sdRoundBox(p, halfSize, uRadius);
        if (d > 0.0) return half4(0.0);

        float2 uv = fragCoord / max(uSize, float2(1.0));
        // Вектор світла: зверху-зліва донизу-праворуч
        float lightGrad = clamp(1.0 - (uv.x * 0.45 + uv.y * 0.75), 0.0, 1.0);

        // 1. Діагональний відблиск по склу (як на панелях розумного дому / iOS 26)
        float sheenBand = smoothstep(0.55, 0.0, abs((uv.x * 0.6 + uv.y * 0.9) - 0.18));
        float sheenAlpha = (uIsDark > 0.5 ? 0.085 : 0.24) * sheenBand * lightGrad;

        // 2. Внутрішній обід (Fresnel / specular rim) уздовж межі
        float edgeDist = -d;
        float rim = smoothstep(6.0, 0.0, edgeDist);
        float topLeftBoost = pow(clamp(1.0 - (uv.x * 0.5 + uv.y * 0.85), 0.0, 1.0), 1.4);
        float bottomRightBounce = pow(clamp(uv.x * 0.5 + uv.y * 0.7 - 0.35, 0.0, 1.0), 2.0) * 0.35;
        float rimIntensity = rim * (0.25 + 0.75 * topLeftBoost + bottomRightBounce);
        float rimAlpha = rimIntensity * (uIsDark > 0.5 ? 0.22 : 0.42);

        // 3. Легка хроматична дисперсія по самому краю 2.5px
        float dispersion = smoothstep(2.5, 0.0, edgeDist);
        half3 tint = mix(half3(1.0), half3(0.86, 0.94, 1.0), dispersion * 0.45 * (1.0 - uv.x));

        float alpha = clamp(sheenAlpha + rimAlpha, 0.0, 0.55);
        return half4(tint * alpha, alpha);
    }
"""

/**
 * Додає ефект поверхні Liquid Glass:
 * на Android 13+ через AGSL [RuntimeShader], на старіших — через багатошаровий градієнт.
 */
fun Modifier.liquidGlassSurface(
    enabled: Boolean,
    cornerRadius: Dp,
    isDark: Boolean,
): Modifier {
    if (!enabled) return this
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        this.liquidGlassAgsl(cornerRadius = cornerRadius, isDark = isDark)
    } else {
        this.liquidGlassFallback(cornerRadius = cornerRadius, isDark = isDark)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.liquidGlassAgsl(
    cornerRadius: Dp,
    isDark: Boolean,
): Modifier = this then LiquidGlassAgslElement(cornerRadius = cornerRadius, isDark = isDark)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private data class LiquidGlassAgslElement(
    val cornerRadius: Dp,
    val isDark: Boolean,
) : ModifierNodeElement<LiquidGlassAgslNode>() {
    override fun create(): LiquidGlassAgslNode = LiquidGlassAgslNode(cornerRadius, isDark)

    override fun update(node: LiquidGlassAgslNode) {
        node.cornerRadius = cornerRadius
        node.isDark = isDark
        node.invalidateCache()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlassAgsl"
        properties["cornerRadius"] = cornerRadius
        properties["isDark"] = isDark
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidGlassAgslNode(
    var cornerRadius: Dp,
    var isDark: Boolean,
) : Modifier.Node(), DrawModifierNode {

    private var shader: RuntimeShader? = null
    private var cachedBrush: ShaderBrush? = null
    private var cachedSize: Size = Size.Unspecified
    private var cachedRadiusPx: Float = -1f
    private var cachedIsDark: Boolean? = null

    fun invalidateCache() {
        cachedBrush = null
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val radiusPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f)
        val brush = if (
            cachedBrush != null &&
            cachedSize == size &&
            cachedRadiusPx == radiusPx &&
            cachedIsDark == isDark
        ) {
            cachedBrush!!
        } else {
            val activeShader = shader ?: RuntimeShader(LIQUID_GLASS_AGSL).also { shader = it }
            activeShader.setFloatUniform("uSize", size.width, size.height)
            activeShader.setFloatUniform("uRadius", radiusPx)
            activeShader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
            ShaderBrush(activeShader).also {
                cachedBrush = it
                cachedSize = size
                cachedRadiusPx = radiusPx
                cachedIsDark = isDark
            }
        }
        drawRoundRect(
            brush = brush,
            cornerRadius = CornerRadius(radiusPx, radiusPx),
        )
    }
}

private fun Modifier.liquidGlassFallback(
    cornerRadius: Dp,
    isDark: Boolean,
): Modifier = drawWithCache {
    val radiusPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f)
    val sheenBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.03f),
                Color.Transparent,
                Color.White.copy(alpha = 0.04f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.36f),
                Color.White.copy(alpha = 0.08f),
                Color.Transparent,
                Color.White.copy(alpha = 0.14f),
            )
        },
        start = Offset.Zero,
        end = Offset(size.width, size.height),
    )
    onDrawWithContent {
        drawContent()
        drawRoundRect(
            brush = sheenBrush,
            cornerRadius = CornerRadius(radiusPx, radiusPx),
        )
    }
}
