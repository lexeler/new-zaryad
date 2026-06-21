package com.lexeler.zaryad.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.lexeler.zaryad.ui.theme.GlassBorder
import com.lexeler.zaryad.ui.theme.accentSoftGradient
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/** Один пункт навигации (для GlassNavBar). */
data class NavItem(val label: String, val iconRes: Int)

/**
 * Плавающая навигация «жидкое стекло»: размывает контент под собой (Haze),
 * матовая капсула с верхним бликом и мягкой тенью. Выбранный пункт — подсвеченная
 * пилюля с акцентом, плавно «переезжающая» по ширине таба.
 */
@Composable
fun GlassNavBar(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(30.dp)
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .shadow(24.dp, shape, clip = false, spotColor = Color.Black, ambientColor = Color.Black)
            .clip(shape)
            // Настоящее размытие фона + полупрозрачная матовая подложка.
            // Без backgroundColor подложка остаётся прозрачной: контент просвечивает даже там,
            // где аппаратное размытие недоступно (старые устройства/софт-рендер).
            .hazeEffect(state = hazeState) {
                blurRadius = 34.dp
                noiseFactor = 0.05f
                tints = listOf(
                    HazeTint(Color(0xB317202B)),
                    HazeTint(Color.White.copy(alpha = 0.05f)),
                )
            }
            .border(BorderStroke(1.dp, GlassBorder), shape)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEachIndexed { i, item ->
            val active = i == selected
            val tint by animateColorAsState(
                targetValue = if (active) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "navTint$i",
            )
            val pad by animateDpAsState(
                targetValue = if (active) 12.dp else 8.dp,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                label = "navPad$i",
            )
            val itemShape = RoundedCornerShape(22.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .then(
                        if (active) Modifier
                            .background(accentSoftGradient(primary))
                            .border(BorderStroke(1.dp, primary.copy(alpha = 0.5f)), itemShape)
                        else Modifier,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (i != selected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        }
                    }
                    .padding(vertical = pad),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    painterResource(item.iconRes),
                    contentDescription = item.label,
                    tint = tint,
                    modifier = Modifier.size(24.dp),
                )
                Text(item.label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
            }
        }
    }
}
