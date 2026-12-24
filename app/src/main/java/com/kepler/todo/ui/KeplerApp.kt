@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kepler.todo.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kepler.todo.data.EmojiCatalog
import com.kepler.todo.data.IncomingPhase
import com.kepler.todo.data.Project
import com.kepler.todo.data.SaveProjectInput
import com.kepler.todo.ui.components.EmojiPickerSheet
import com.kepler.todo.ui.components.KeplerBottomNav
import com.kepler.todo.ui.components.SidebarContent
import com.kepler.todo.ui.screens.CalendarPickerDialog
import com.kepler.todo.ui.screens.CalendarScreen
import com.kepler.todo.ui.screens.ConfirmDialog
import com.kepler.todo.ui.screens.DeviceTransferDialog
import com.kepler.todo.ui.screens.IncomingTransferDialog
import com.kepler.todo.ui.screens.ProjectDialog
import com.kepler.todo.ui.screens.ProjectsScreen
import com.kepler.todo.ui.screens.SettingsDialog
import com.kepler.todo.ui.screens.TaskDetailSheet
import com.kepler.todo.ui.screens.TaskListScreen
import com.kepler.todo.ui.filterTasks
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class ProjectDialogRequest(val project: Project?)
private data class EmojiRequest(val onSelect: (String) -> Unit, val onClear: (() -> Unit)? = null)
private data class DateRequest(
    val title: String,
    val initialDate: String,
    val initialTime: String = "",
    val onPicked: (String, String) -> Unit,
)
private data class ConfirmRequest(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val destructive: Boolean = false,
    val onConfirm: () -> Unit,
)

@Composable
fun KeplerApp(vm: KeplerViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val syncInfo by vm.syncInfo.collectAsStateWithLifecycle()
    val discovered by vm.discovered.collectAsStateWithLifecycle()
    val discovering by vm.discovering.collectAsStateWithLifecycle()
    val outgoing by vm.outgoing.collectAsStateWithLifecycle()
    val incoming by vm.incoming.collectAsStateWithLifecycle()

    val projects = snapshot?.projects.orEmpty()
    val tasks = snapshot?.tasks.orEmpty()
    val workspaceName = snapshot?.workspaceName.orEmpty()

    // ------------------------------------------------------------- UI state
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    var activeView by rememberSaveable { mutableStateOf(SmartView.TODAY.id) }
    var groupBy by rememberSaveable { mutableStateOf("status") }
    var search by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var selectedTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var browseDate by rememberSaveable { mutableStateOf(todayIso()) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var transferOpen by rememberSaveable { mutableStateOf(false) }

    var projectDialog by remember { mutableStateOf<ProjectDialogRequest?>(null) }
    var emojiRequest by remember { mutableStateOf<EmojiRequest?>(null) }
    var dateRequest by remember { mutableStateOf<DateRequest?>(null) }
    var confirmRequest by remember { mutableStateOf<ConfirmRequest?>(null) }

    val emojiGroups = remember { EmojiCatalog.load(context) }

    // ------------------------------------------------------------- Messages
    LaunchedEffect(Unit) {
        vm.messages.collect { toast ->
            snackbarHostState.currentSnackbarData?.dismiss()
            launch {
                val result = snackbarHostState.showSnackbar(
                    message = toast.message,
                    actionLabel = toast.actionLabel,
                    duration = if (toast.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) toast.onAction?.invoke()
            }
        }
    }

    // Auto-dismiss a successful incoming transfer after a few seconds.
    LaunchedEffect(incoming?.id, incoming?.phase) {
        val state = incoming
        if (state != null && state.phase == IncomingPhase.DONE) {
            delay(5000)
            vm.dismissIncoming()
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            launch { snackbarHostState.showSnackbar(message) }
        }
    }

    val selectView: (String) -> Unit = { view ->
        activeView = view
        selectedTaskId = null
        scope.launch { drawerState.close() }
    }

    val currentProject = if (activeView.startsWith("proj:")) {
        projects.firstOrNull { it.id == activeView.removePrefix("proj:") }
    } else null

    val title = viewTitle(activeView, projects)
    val viewTasks = tasksForView(tasks, activeView)
    val filteredViewTasks = remember(viewTasks, search, projects) { filterTasks(viewTasks, search, projects) }
    val today = todayIso()
    val todayCount = tasks.count { it.dueDate.isNotBlank() && it.dueDate <= today && it.status != "done" }
    val hasOverdue = tasks.any { it.dueDate.isNotBlank() && it.dueDate < today && it.status != "done" }
    val inboxCount = tasks.count { it.projectId == null && it.status != "done" }
    val subtitle = when (activeView) {
        SmartView.PROJECTS.id -> "${projects.size} project${if (projects.size == 1) "" else "s"} · ${tasks.size} tasks"
        SmartView.CALENDAR.id -> "Tap a day to see what's due"
        else -> {
            val q = search.trim()
            if (q.isNotEmpty()) "${filteredViewTasks.size} task${if (filteredViewTasks.size == 1) "" else "s"} · search \"$q\""
            else "${filteredViewTasks.size} task${if (filteredViewTasks.size == 1) "" else "s"} · ${workspaceName}"
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(292.dp),
                drawerShape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp),
                drawerContainerColor = Color(0xFF060913),
                drawerContentColor = Color(0xFFF1F5F9),
                windowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                SidebarContent(
                    workspaceName = workspaceName,
                    activeView = activeView,
                    projects = projects,
                    tasks = tasks,
                    onSelectView = selectView,
                    onCollapse = { scope.launch { drawerState.close() } },
                    onCreateProject = {
                        scope.launch { drawerState.close() }
                        projectDialog = ProjectDialogRequest(null)
                    },
                    onEditProject = { project ->
                        scope.launch { drawerState.close() }
                        projectDialog = ProjectDialogRequest(project)
                    },
                    onPickProjectEmoji = { project ->
                        scope.launch { drawerState.close() }
                        emojiRequest = EmojiRequest(onSelect = { vm.setProjectEmoji(project.id, it) })
                    },
                )
            }
        },
    ) {
        Scaffold(
            containerColor = SpaceBlack,
            bottomBar = {
                KeplerBottomNav(
                    activeView = activeView,
                    todayCount = todayCount,
                    hasOverdue = hasOverdue,
                    inboxCount = inboxCount,
                    onSelectView = selectView,
                )
            },
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = Color(0xFF1E293B),
                        contentColor = Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }
            },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceTab)
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Open sidebar", tint = Color(0xFFCBD5E1), modifier = Modifier.size(21.dp))
                        }
                        Column(modifier = Modifier.weight(1f).padding(start = 2.dp, end = 4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (currentProject != null) {
                                    Text(currentProject.emoji, fontSize = 15.sp)
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    text = title,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = subtitle,
                                color = Color(0xFF64748B),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = {
                            if (searchOpen) search = ""
                            searchOpen = !searchOpen
                        }) {
                            Icon(
                                imageVector = if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = if (searchOpen) "Close search" else "Search",
                                tint = if (searchOpen) Color(0xFFA5B4FC) else Color(0xFFCBD5E1),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(onClick = {
                            browseDate = todayIso()
                            selectView(SmartView.CALENDAR.id)
                        }) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = "Open calendar",
                                tint = if (activeView == SmartView.CALENDAR.id) Color(0xFF5EEAD4) else Color(0xFFCBD5E1),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(onClick = { settingsOpen = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = Color(0xFFCBD5E1), modifier = Modifier.size(19.dp))
                        }
                    }

                    AnimatedVisibility(visible = searchOpen) {
                        SearchField(
                            value = search,
                            onValueChange = { search = it },
                            onClear = { search = "" },
                            onDone = {},
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E293B).copy(alpha = 0.7f)))
                }
            },
            floatingActionButton = {
                when (activeView) {
                    SmartView.PROJECTS.id -> ExtendedFloatingActionButton(
                        onClick = { projectDialog = ProjectDialogRequest(null) },
                        containerColor = IndigoAccent,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = { Text("New Project", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    )
                    SmartView.CALENDAR.id -> ExtendedFloatingActionButton(
                        onClick = { browseDate = todayIso() },
                        containerColor = Color(0xFF0F766E),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        icon = { Icon(Icons.Filled.Today, contentDescription = null) },
                        text = { Text("Today", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    )
                }
            },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                when {
                    snapshot == null && loading -> LoadingState()
                    snapshot == null -> ErrorState(error ?: "Could not load workspace") { vm.refresh() }
                    activeView == SmartView.PROJECTS.id -> ProjectsScreen(
                        projects = projects,
                        tasks = tasks,
                        search = search,
                        onOpenProject = { id -> selectView("proj:$id") },
                        onCreateProject = { projectDialog = ProjectDialogRequest(null) },
                        onEditProject = { projectDialog = ProjectDialogRequest(it) },
                        onTogglePin = { project -> vm.setProjectPinned(project.id, !project.isPinned) },
                        onPickEmoji = { project ->
                            emojiRequest = EmojiRequest(onSelect = { vm.setProjectEmoji(project.id, it) })
                        },
                    )
                    activeView == SmartView.CALENDAR.id -> CalendarScreen(
                        selectedDate = browseDate,
                        onSelectDate = { browseDate = it },
                        tasks = tasks,
                        projects = projects,
                        onOpenTask = { selectedTaskId = it },
                        onToggleTaskDone = vm::toggleTaskDone,
                        onToggleStar = { vm.toggleTaskStar(it.id) },
                        onDeleteTask = { vm.deleteTask(it) },
                    )
                    else -> TaskListScreen(
                        activeView = activeView,
                        tasks = viewTasks,
                        projects = projects,
                        allTasks = tasks,
                        search = search,
                        groupBy = groupBy,
                        onGroupByChange = { groupBy = it },
                        onCreateTask = { input -> vm.createTask(input) },
                        onOpenTask = { selectedTaskId = it },
                        onToggleTaskDone = vm::toggleTaskDone,
                        onToggleStar = { vm.toggleTaskStar(it.id) },
                        onDeleteTask = { vm.deleteTask(it) },
                        onRequestDate = { initialDate, initialTime, onPicked ->
                            dateRequest = DateRequest("Due Date & Time", initialDate, initialTime, onPicked)
                        },
                        onMessage = showMessage,
                    )
                }
            }
        }
    }

    // ------------------------------------------------------------- Task sheet
    val selectedTask = selectedTaskId?.let { id -> tasks.firstOrNull { it.id == id } }
    if (selectedTask != null) {
        TaskDetailSheet(
            task = selectedTask,
            projects = projects,
            onDismiss = { selectedTaskId = null },
            onUpdate = { updated -> vm.updateTask(updated) },
            onDelete = { vm.deleteTask(selectedTask.id) },
            onDuplicate = { vm.duplicateTask(selectedTask.id) },
            onAddSubtask = { title -> vm.addSubtask(selectedTask.id, title) },
            onToggleSubtask = { subtaskId, done -> vm.toggleSubtask(selectedTask.id, subtaskId, done) },
            onDeleteSubtask = { subtaskId -> vm.deleteSubtask(selectedTask.id, subtaskId) },
            onPickEmoji = { onSelect, onClear -> emojiRequest = EmojiRequest(onSelect, onClear) },
            onRequestDate = { initialDate, initialTime, onPicked ->
                dateRequest = DateRequest("Due Date & Time", initialDate, initialTime, onPicked)
            },
        )
    }

    // --------------------------------------------------------- Project dialog
    projectDialog?.let { request ->
        val editing = request.project
        ProjectDialog(
            project = editing,
            onDismiss = { projectDialog = null },
            onSave = { input: SaveProjectInput -> vm.saveProject(input) },
            onDelete = if (editing != null) {
                { project ->
                    confirmRequest = ConfirmRequest(
                        title = "Delete project?",
                        message = "\"${project.name}\" will be removed. Its tasks stay in your workspace and move to Inbox.",
                        confirmLabel = "Delete",
                        destructive = true,
                        onConfirm = {
                            vm.deleteProject(project.id)
                            if (activeView == "proj:${project.id}") activeView = SmartView.PROJECTS.id
                        },
                    )
                }
            } else null,
            onPickEmoji = { onSelect -> emojiRequest = EmojiRequest(onSelect = onSelect) },
        )
    }

    // ---------------------------------------------------------- Emoji picker
    emojiRequest?.let { request ->
        EmojiPickerSheet(
            groups = emojiGroups,
            onSelect = { emoji ->
                request.onSelect(emoji)
                emojiRequest = null
            },
            onDismiss = { emojiRequest = null },
            onClear = request.onClear?.let { clear ->
                {
                    clear()
                    emojiRequest = null
                }
            },
        )
    }

    // ----------------------------------------------------------- Date picker
    dateRequest?.let { request ->
        CalendarPickerDialog(
            title = request.title,
            initialDate = request.initialDate,
            initialTime = request.initialTime,
            tasks = tasks,
            projects = projects,
            onPicked = { iso, time ->
                request.onPicked(iso, time)
                dateRequest = null
            },
            onDismiss = { dateRequest = null },
        )
    }

    // -------------------------------------------------------------- Settings
    if (settingsOpen) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        SettingsDialog(
            workspaceName = workspaceName,
            dbPath = snapshot?.dbPath.orEmpty(),
            taskCount = tasks.size,
            projectCount = projects.size,
            localInfo = syncInfo,
            onDismiss = { settingsOpen = false },
            onSaveWorkspaceName = { name -> vm.saveWorkspaceName(name) },
            onOpenTransfer = {
                settingsOpen = false
                vm.clearOutgoing()
                transferOpen = true
            },
            onCopyJson = {
                vm.exportJson { json ->
                    if (json != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("Kepler Todo JSON", json))
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            launch { snackbarHostState.showSnackbar("JSON backup copied to clipboard") }
                        }
                    } else {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            launch { snackbarHostState.showSnackbar("Could not export workspace JSON") }
                        }
                    }
                }
            },
            onResetDemo = {
                confirmRequest = ConfirmRequest(
                    title = "Restore demo data?",
                    message = "This deletes all current projects, tasks, and subtasks and restores the sample Kepler workspace. This cannot be undone.",
                    confirmLabel = "Restore",
                    destructive = true,
                    onConfirm = { vm.resetDemoData() },
                )
            },
        )
    }

    // ---------------------------------------------------------- LAN transfer
    if (transferOpen) {
        DeviceTransferDialog(
            localInfo = syncInfo,
            workspaceName = workspaceName,
            discovered = discovered,
            discovering = discovering,
            outgoing = outgoing,
            onDiscover = { vm.discoverDevices() },
            onTransfer = { device -> vm.sendToDevice(device) },
            onTransferAddress = { host, port -> vm.sendToAddress(host, port) },
            onCancelOutgoing = { vm.cancelOutgoing() },
            onDismiss = {
                if (outgoing?.running != true) {
                    vm.clearOutgoing()
                    transferOpen = false
                }
            },
        )
    }

    incoming?.let { state ->
        IncomingTransferDialog(
            state = state,
            onAccept = { id -> vm.acceptIncoming(id) },
            onRefuse = { id -> vm.refuseIncoming(id) },
            onDismiss = { vm.dismissIncoming() },
        )
    }

    // --------------------------------------------------------------- Confirm
    confirmRequest?.let { request ->
        ConfirmDialog(
            title = request.title,
            message = request.message,
            confirmLabel = request.confirmLabel,
            destructive = request.destructive,
            onConfirm = request.onConfirm,
            onDismiss = { confirmRequest = null },
        )
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(140)
        runCatching { focusRequester.requestFocus() }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
            .focusRequester(focusRequester),
        singleLine = true,
        placeholder = { Text("Search tasks and projects...", color = Color(0xFF64748B), fontSize = 13.sp) },
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(17.dp))
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = onClear) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                }
            }
        } else null,
        shape = RoundedCornerShape(12.dp),
        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onDone() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = IndigoAccent,
            unfocusedBorderColor = BorderSlate,
            focusedContainerColor = SurfaceField,
            unfocusedContainerColor = SurfaceField,
            cursorColor = IndigoAccent,
        ),
    )
}

@Composable
private fun LoadingState() {
    Column(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        CircularProgressIndicator(color = IndigoAccent, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
        Text("Loading workspace...", color = Color(0xFF64748B), fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Color(0xFFF43F5E).copy(alpha = 0.14f))
                .border(1.dp, Color(0xFFF43F5E).copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = Color(0xFFFDA4AF), modifier = Modifier.size(22.dp))
        }
        Text("Could not load workspace", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
        Text(message, color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Surface(
            onClick = onRetry,
            shape = RoundedCornerShape(12.dp),
            color = IndigoAccent,
            modifier = Modifier.padding(top = 16.dp),
        ) {
            Text("Retry", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp))
        }
    }
}
