package com.kepler.todo.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kepler.todo.ui.SmartView

@Composable
fun KeplerBottomNav(
    activeView: String,
    todayCount: Int,
    hasOverdue: Boolean,
    inboxCount: Int,
    onSelectView: (String) -> Unit,
) {
    NavigationBar(containerColor = Color(0xFF090E1A), contentColor = Color(0xFFCBD5E1)) {
        val items = listOf(
            Triple(SmartView.TODAY.id, "Today", Icons.Filled.Today),
            Triple(SmartView.PROJECTS.id, "Projects", Icons.Filled.FolderOpen),
            Triple(SmartView.CALENDAR.id, "Calendar", Icons.Filled.CalendarMonth),
            Triple(SmartView.INBOX.id, "Inbox", Icons.Filled.Inbox),
        )
        items.forEach { (id, label, icon) ->
            val selected = activeView == id || (id == SmartView.PROJECTS.id && activeView.startsWith("proj:"))
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectView(id) },
                icon = {
                    val count = when (id) { SmartView.TODAY.id -> todayCount; SmartView.INBOX.id -> inboxCount; else -> 0 }
                    BadgedBox(badge = {
                        if (count > 0) Badge(containerColor = if (id == SmartView.TODAY.id && hasOverdue) Color(0xFFEF4444) else Color(0xFF6366F1)) {
                            Text(if (count > 99) "99+" else count.toString(), fontSize = 9.sp)
                        }
                    }) { Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp)) }
                },
                label = { Text(label, fontSize = 10.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color(0xFFC7D2FE), selectedTextColor = Color(0xFFC7D2FE),
                    indicatorColor = Color(0xFF242A45), unselectedIconColor = Color(0xFF94A3B8),
                    unselectedTextColor = Color(0xFF94A3B8),
                ),
            )
        }
    }
}
