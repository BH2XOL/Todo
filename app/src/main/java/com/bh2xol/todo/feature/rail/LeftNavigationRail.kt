package com.bh2xol.todo.feature.rail

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.NavModule
import java.io.File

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
    avatarImagePath: String = "",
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
            .width(64.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showAvatar) {
                val initials = avatarLabel.take(2).uppercase().ifBlank { "BH" }
                val avatarBitmap = remember(avatarImagePath) {
                    if (avatarImagePath.isBlank()) {
                        null
                    } else {
                        runCatching {
                            val file = File(avatarImagePath)
                            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
                        }.getOrNull()
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f),
                            shape = CircleShape,
                        )
                        .semantics {
                            contentDescription = avatarLabel.ifBlank { "Account" }
                        }
                        .clickable(role = Role.Button, onClick = onAvatarClick),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarBitmap != null) {
                        Image(
                            bitmap = avatarBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = initials,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailIconItem(
    module: NavModule,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val label = tr("nav.${module.key}")
    val pillBg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            Color.Transparent
        },
        label = "rail_pill_bg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "rail_icon_tint",
    )

    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip {
                Text(label)
            }
        },
        state = rememberTooltipState(),
    ) {
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(pillBg)
                .semantics {
                    contentDescription = label
                    this.selected = selected
                }
                .clickable(role = Role.Tab, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            NavModuleIcon(module = module, tint = iconTint, size = 21.dp)
        }
    }
}
