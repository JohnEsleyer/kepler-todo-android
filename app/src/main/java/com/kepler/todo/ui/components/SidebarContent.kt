@file:OptIn(ExperimentalLayoutApi::class)

package com.kepler.todo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kepler.todo.data.Project
import com.kepler.todo.data.Task
import com.kepler.todo.ui.BorderSlate
import com.kepler.todo.ui.SurfaceField
import com.kepler.todo.ui.getColor
import com.kepler.todo.ui.isoOffset

private data class SidebarSmartView(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val count: Int,
    val colorId: String,
    val alert: Boolean = false,
)

@Composable
fun SidebarContent(
    workspaceName: String,
    activeView: String,
    projects: List<Project>,
    tasks: List<Task>,
    onSelectView: (String) -> Unit,
    onCollapse: () -> Unit,
    onCreateProject: () -> Unit,
    onEditProject: (Project) -> Unit,
    onPickProjectEmoji: (Project) -> Unit,
) {
    val today = isoOffset(0)
    val hasOverdue = tasks.any { it.dueDate.isNotBlank() && it.dueDate < today && it.status != "done" }
    val totalDone = tasks.count { it.status == "done" }

    val smartViews = listOf(
        SidebarSmartView("projects", "Projects", Icons.Outlined.Folder, projects.size, "indigo"),
        SidebarSmartView(
            "today", "Today", Icons.Outlined.WbSunny,
            tasks.count { it.dueDate.isNotBlank() && it.dueDate <= today && it.status != "done" }, "solar", hasOverdue,
        ),
        SidebarSmartView(
            "upcoming", "Calendar", Icons.Outlined.CalendarMonth,
            tasks.count { it.dueDate.isNotBlank() && it.status != "done" }, "teal",
        ),
        SidebarSmartView(
            "inbox", "Inbox", Icons.Outlined.Inbox,
            tasks.count { it.projectId == null && it.status != "done" }, "slate",
        ),
        SidebarSmartView(
            "starred", "Starred", Icons.Outlined.Star,
            tasks.count { it.starred && it.status != "done" }, "solar",
        ),
        SidebarSmartView(
            "all", "All Tasks", Icons.Outlined.Layers,
            tasks.count { it.status != "done" }, "celestial",
        ),
        SidebarSmartView("completed", "Completed", Icons.Outlined.CheckCircle, totalDone, "emerald"),
    )

    val tagCounts = LinkedHashMap<String, Int>()
    tasks.forEach { t -> t.tags.forEach { tag -> tagCounts[tag] = (tagCounts[tag] ?: 0) + 1 } }
    val topTags = tagCounts.entries.sortedByDescending { it.value }.take(8)
    val pinnedProjects = projects.filter { it.isPinned }
    val otherProjects = projects.filterNot { it.isPinned }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(Color(0xFF060913))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header with explicit < collapse button.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(start = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Layers, contentDescription = null, tint = Color(0xFF818CF8), modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "WORKSPACE",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = workspaceName,
                    color = Color(0xFF64748B),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, BorderSlate, RoundedCornerShape(9.dp))
                    .clickable(onClick = onCollapse),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.ChevronLeft, contentDescription = "Collapse sidebar", tint = Color(0xFFCBD5E1), modifier = Modifier.size(17.dp))
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E293B).copy(alpha = 0.7f)))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Smart views
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SectionLabel("Focus", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                smartViews.forEach { view ->
                    val col = getColor(view.colorId)
                    val active = activeView == view.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) col.soft else Color.Transparent)
                            .border(1.dp, if (active) col.border else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { onSelectView(view.id) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = view.icon,
                            contentDescription = null,
                            tint = if (active) col.hex else Color(0xFF94A3B8),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = view.label,
                            color = if (active) Color.White else Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        val badgeShape = RoundedCornerShape(6.dp)
                        val badgeBg = when {
                            view.alert -> Color(0xFFF43F5E).copy(alpha = 0.25f)
                            view.count == 0 -> Color(0xFF1E293B).copy(alpha = 0.55f)
                            active -> col.hex.copy(alpha = 0.28f)
                            else -> col.hex.copy(alpha = 0.18f)
                        }
                        val badgeBorder = when {
                            view.alert -> Color(0xFFFB7185).copy(alpha = 0.75f)
                            view.count == 0 -> Color(0xFF334155)
                            active -> col.hex
                            else -> col.hex.copy(alpha = 0.55f)
                        }
                        val badgeText = when {
                            view.alert -> Color(0xFFFFE4E6)
                            view.count == 0 -> Color(0xFF94A3B8)
                            active -> Color.White
                            else -> col.text
                        }
                        Box(
                            modifier = Modifier
                                .clip(badgeShape)
                                .background(badgeBg)
                                .border(1.dp, badgeBorder, badgeShape)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = view.count.toString(),
                                color = badgeText,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Pinned projects
            if (pinnedProjects.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.PushPin, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(5.dp))
                        SectionLabel("Pinned")
                    }
                    pinnedProjects.forEach { p ->
                        SidebarProjectRow(p, activeView, tasks, onSelectView, onEditProject, onPickProjectEmoji)
                    }
                }
            }

            // All projects
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionLabel("Projects", modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(onClick = onCreateProject),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "New Project", tint = Color(0xFF94A3B8), modifier = Modifier.size(15.dp))
                    }
                }
                otherProjects.forEach { p ->
                    SidebarProjectRow(p, activeView, tasks, onSelectView, onEditProject, onPickProjectEmoji)
                }
                if (pinnedProjects.isEmpty() && otherProjects.isEmpty()) {
                    Text(
                        "No projects yet.",
                        color = Color(0xFF475569),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }

            // Tags
            if (topTags.isNotEmpty()) {
                Column {
                    SectionLabel("Tags", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val tagColors = listOf("indigo", "celestial", "quantum", "emerald", "solar", "nebula")
                        topTags.forEachIndexed { i, (tag, count) ->
                            val col = getColor(tagColors[i % tagColors.size])
                            val active = activeView == "tag:$tag"
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (active) col.soft else Color(0xFF0B0F19))
                                    .border(1.dp, if (active) col.border else Color(0xFF1E293B), RoundedCornerShape(999.dp))
                                    .clickable { onSelectView("tag:$tag") }
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "#$tag",
                                    color = if (active) Color.White else Color(0xFF94A3B8),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.width(5.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.Black.copy(alpha = 0.3f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = count.toString(),
                                        color = if (active) Color.White else col.text,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Footer
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E293B).copy(alpha = 0.7f)))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(7.dp).clip(CircleShape).background(getColor("emerald").hex)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$totalDone completed · ${tasks.size} total",
                color = Color(0xFFCBD5E1),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SidebarProjectRow(
    project: Project,
    activeView: String,
    tasks: List<Task>,
    onSelectView: (String) -> Unit,
    onEditProject: (Project) -> Unit,
    onPickProjectEmoji: (Project) -> Unit,
) {
    val col = getColor(project.color)
    val active = activeView == "proj:${project.id}"
    val openCount = tasks.count { it.projectId == project.id && it.status != "done" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) col.soft else Color.Transparent)
            .border(1.dp, if (active) col.border else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable { onSelectView("proj:${project.id}") }
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Colored accent bar.
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(col.hex.copy(alpha = if (active) 1f else 0.65f))
        )
        Spacer(Modifier.width(5.dp))
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onPickProjectEmoji(project) },
            contentAlignment = Alignment.Center,
        ) {
            Text(project.emoji, fontSize = 15.sp, maxLines = 1)
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = project.name,
            color = if (active) Color.White else Color(0xFF94A3B8),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onEditProject(project) }, modifier = Modifier.size(26.dp)) {
            Icon(Icons.Filled.Settings, contentDescription = "Project settings", tint = Color(0xFF64748B), modifier = Modifier.size(13.dp))
        }
        val projBadgeBg = when {
            openCount == 0 -> Color(0xFF1E293B).copy(alpha = 0.55f)
            active -> col.hex.copy(alpha = 0.28f)
            else -> col.hex.copy(alpha = 0.18f)
        }
        val projBadgeBorder = when {
            openCount == 0 -> Color(0xFF334155)
            active -> col.hex
            else -> col.hex.copy(alpha = 0.55f)
        }
        val projBadgeText = when {
            openCount == 0 -> Color(0xFF94A3B8)
            active -> Color.White
            else -> col.text
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(projBadgeBg)
                .border(1.dp, projBadgeBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(openCount.toString(), color = projBadgeText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(2.dp))
    }
}
