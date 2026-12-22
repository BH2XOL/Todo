package com.bh2xol.todo.feature.rail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.model.NavModule

object RailLayoutFilter {
    /** Return visible modules in locked top-to-bottom order; Settings is never hidden. */
    fun visibleModules(hiddenModules: Set<NavModule>, isPhoneCompact: Boolean = false): List<NavModule> {
        return NavModule.entries.filter { module ->
            if (!module.hideable) return@filter true
            if (isPhoneCompact && (module == NavModule.HABIT || module == NavModule.COUNTDOWN)) {
                return@filter false
            }
            module !in hiddenModules
        }
    }
}

/**
 * Leftmost vertical navigation rail without any horizontal divider line between Countdown and Assistant.
 */
@Composable
fun LeftNavigationRail(
    selectedModule: NavModule,
    hiddenModules: Set<NavModule>,
    showAvatar: Boolean,
    avatarLabel: String,
    onSelectModule: (NavModule) -> Unit,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = RailLayoutFilter.visibleModules(hiddenModules)
    val topModules = visible.filter { it != NavModule.ASSISTANT && it != NavModule.SETTINGS }
    val bottomModules = visible.filter { it == NavModule.ASSISTANT || it == NavModule.SETTINGS }

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(58.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showAvatar) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onAvatarClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = avatarLabel.take(2).uppercase().ifBlank { "BH" },
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            topModules.forEach { module ->
                RailIconItem(
                    module = module,
                    selected = module == selectedModule,
                    onClick = { onSelectModule(module) },
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            bottomModules.forEach { module ->
                RailIconItem(
                    module = module,
                    selected = module == selectedModule,
                    onClick = { onSelectModule(module) },
                )
            }
        }
    }
}

@Composable
private fun RailIconItem(
    module: NavModule,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        NavModuleIcon(module = module, tint = tint, size = 21.dp)
    }
}
