package com.kepler.todo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kepler.todo.data.Project
import com.kepler.todo.data.Task
import com.kepler.todo.ui.getColor

/**
 * Projects overview: a top-down list of full-width horizontal rows, matching
 * the desktop layout (no square cards).
 */
@Composable
fun ProjectsScreen(
    projects: List<Project>,
    tasks: List<Task>,
    search: String,
    onOpenProject: (String) -> Unit,
    onCreateProject: () -> Unit,
    onEditProject: (Project) -> Unit,
    onTogglePin: (Project) -> Unit,
    onPickEmoji: (Project) -> Unit,
) {
    val q = search.trim().lowercase()
    val filtered = projects.filter {
        q.isEmpty() || it.name.lowercase().contains(q) || it.description.lowercase().contains(q)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(filtered, key = { it.id }) { project ->
            ProjectRow(
                project = project,
                tasks = tasks,
                onOpen = { onOpenProject(project.id) },
                onEdit = { onEditProject(project) },
                onTogglePin = { onTogglePin(project) },
                onPickEmoji = { onPickEmoji(project) },
            )
        }

        if (filtered.isEmpty() && q.isNotEmpty()) {
            item("empty-search") {
                SurfaceHint("No projects match \"${search.trim()}\".")
            }
        }

        item("new-project") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF060913).copy(alpha = 0.7f))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(18.dp))
                    .clickable(onClick = onCreateProject)
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF0B0F19))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("New Project", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Text("Pick an emoji & color", color = Color(0xFF475569), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SurfaceHint(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
            .padding(vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color(0xFF64748B), fontSize = 12.sp)
    }
}

@Composable
private fun ProjectRow(
    project: Project,
    tasks: List<Task>,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onPickEmoji: () -> Unit,
) {
    val col = getColor(project.color)
    val pts = tasks.filter { it.projectId == project.id }
    val done = pts.count { it.status == "done" }
    val active = pts.count { it.status == "in_progress" }
    val open = pts.size - done
    val pct = if (pts.isEmpty()) 0 else (done * 100) / pts.size

    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    0f to col.soft,
                    0.62f to Color(0xFF070B14).copy(alpha = 0.97f),
                    1f to Color(0xFF070B14),
                )
            )
            .border(1.dp, col.border, shape)
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Colored left accent strip.
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(col.hex)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF020617).copy(alpha = 0.65f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onPickEmoji),
                contentAlignment = Alignment.Center,
            ) {
                Text(project.emoji, fontSize = 21.sp, maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = project.description.ifBlank { "No description yet." },
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(pct / 100f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(col.hex),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "$active active · $open open",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(text = "$pct%", color = col.text, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.width(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onTogglePin),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = if (project.isPinned) "Unpin project" else "Pin project",
                        tint = if (project.isPinned) Color(0xFFFCD34D) else Color(0xFF475569),
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onEdit),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Project settings",
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(15.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = Color(0xFF475569),
                    modifier = Modifier.size(18.dp),
                )
            }
            }
        }
    }
}
