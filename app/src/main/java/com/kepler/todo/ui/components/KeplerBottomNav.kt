package com.kepler.todo.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kepler.todo.ui.SmartView
import com.kepler.todo.ui.getColor

private data class NavTab(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val colorId: String,
)

private val NAV_TABS = listOf(
    NavTab(SmartView.TODAY.id, "Today", Icons.Filled.Today, Icons.Outlined.Today, "solar"),
    NavTab(SmartView.PROJECTS.id, "Projects", Icons.Filled.FolderOpen, Icons.Outlined.FolderOpen, "indigo"),
    NavTab(SmartView.CALENDAR.id, "Calendar", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "teal"),
    NavTab(SmartView.INBOX.id, "Inbox", Icons.Filled.Inbox, Icons.Outlined.Inbox, "celestial"),
)

private val NavSurfaceColor = Color(0xFF070C18)

@Composable
fun KeplerBottomNav(
    activeView: String,
    todayCount: Int,
    hasOverdue: Boolean,
    inboxCount: Int,
    onSelectView: (String) -> Unit,
) {
    val selectedIndex = NAV_TABS.indexOfFirst { tab ->
        activeView == tab.id || (tab.id == SmartView.PROJECTS.id && activeView.startsWith("proj:"))
    }
    var lastValidIndex by remember { mutableIntStateOf(if (selectedIndex >= 0) selectedIndex else 0) }
    if (selectedIndex >= 0) {
        lastValidIndex = selectedIndex
    }

    val activeAccent = getColor(NAV_TABS[lastValidIndex].colorId)
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (selectedIndex >= 0) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "nav-indicator-alpha",
    )
    val indicatorFill by animateColorAsState(
        targetValue = activeAccent.soft.copy(alpha = 0.22f),
        animationSpec = tween(durationMillis = 220),
        label = "nav-indicator-fill",
    )
    val indicatorBorder by animateColorAsState(
        targetValue = activeAccent.border.copy(alpha = 0.52f),
        animationSpec = tween(durationMillis = 220),
        label = "nav-indicator-border",
    )
    val indicatorBarColor by animateColorAsState(
        targetValue = activeAccent.hex,
        animationSpec = tween(durationMillis = 220),
        label = "nav-indicator-bar",
    )

    Surface(
        color = NavSurfaceColor,
        contentColor = Color(0xFFCBD5E1),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            // Subtle top divider matching Kepler's deep-space chrome.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFF1E293B).copy(alpha = 0.85f))
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .height(56.dp),
            ) {
                val tabWidth = maxWidth / NAV_TABS.size
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * lastValidIndex,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "nav-indicator-offset",
                )

                // Shared sliding focus capsule behind the active tab.
                Box(
                    modifier = Modifier
                        .offset { IntOffset(indicatorOffset.roundToPx(), 0) }
                        .width(tabWidth)
                        .fillMaxHeight()
                        .padding(horizontal = 4.dp)
                        .graphicsLayer { alpha = indicatorAlpha }
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                0f to indicatorFill,
                                1f to indicatorFill.copy(alpha = 0.08f),
                            )
                        )
                        .border(1.dp, indicatorBorder, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    // Bright top accent pill for unmistakable focus.
                    Box(
                        modifier = Modifier
                            .padding(top = 0.dp)
                            .width(28.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                            .background(indicatorBarColor)
                    )
                }

                // Tab items row.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NAV_TABS.forEachIndexed { index, tab ->
                        val selected = index == selectedIndex
                        val accent = getColor(tab.colorId)
                        val count = when (tab.id) {
                            SmartView.TODAY.id -> todayCount
                            SmartView.INBOX.id -> inboxCount
                            else -> 0
                        }
                        val isAlert = tab.id == SmartView.TODAY.id && hasOverdue

                        KeplerBottomNavItem(
                            tab = tab,
                            selected = selected,
                            accentColor = accent.hex,
                            labelColor = accent.text,
                            badgeCount = count,
                            badgeAlert = isAlert,
                            onClick = { onSelectView(tab.id) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeplerBottomNavItem(
    tab: NavTab,
    selected: Boolean,
    accentColor: Color,
    labelColor: Color,
    badgeCount: Int,
    badgeAlert: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val iconColor by animateColorAsState(
        targetValue = if (selected) accentColor else Color(0xFF7C8DA6),
        animationSpec = tween(durationMillis = 200),
        label = "nav-icon-color",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) labelColor else Color(0xFF7C8DA6),
        animationSpec = tween(durationMillis = 200),
        label = "nav-text-color",
    )
    val iconScale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.90f
            selected -> 1.08f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = 0.48f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "nav-icon-scale",
    )
    val rowScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "nav-row-scale",
    )

    Column(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
            }
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(2.dp))
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.label,
                tint = iconColor,
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 12.dp, y = (-6).dp)
                        .widthIn(min = 19.dp)
                        .height(19.dp)
                        .clip(CircleShape)
                        .background(if (badgeAlert) Color(0xFFEF4444) else Color(0xFF6366F1))
                        .border(1.5.dp, NavSurfaceColor, CircleShape)
                        .padding(horizontal = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = Color.White,
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = tab.label,
            color = textColor,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}
