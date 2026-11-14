package com.schooltoday.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/*
 * Великі заокруглення — характерна риса Material 3 Expressive.
 * 28 dp для карток і 36 dp для аркушів повторюють пластику старого
 * застосунку, але без градієнтів і важких тіней.
 */
internal val SchoolShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)
