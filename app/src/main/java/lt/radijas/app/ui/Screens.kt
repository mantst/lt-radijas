@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package lt.radijas.app.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.platform.LocalConfiguration
import lt.radijas.app.playback.AudioEffects
import kotlin.math.roundToInt
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lt.radijas.app.data.Station
import java.text.Normalizer
import kotlin.math.max

@Composable
fun RadioAppScreen(vm: MainViewModel, onOpenBatterySettings: () -> Unit) {
    val stations by vm.stations.collectAsStateWithLifecycle()
    val favIds by vm.favorites.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val sleepEndsAt by vm.sleepEndsAt.collectAsStateWithLifecycle()
    val hiddenIds by vm.hidden.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(if (favIds.isEmpty()) 1 else 0) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var reorder by rememberSaveable { mutableStateOf(false) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Station?>(null) }
    var showHidden by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }

    // Platus ekranas: telefonas horizontaliai, planšetė, automobilio multimedija
    val cfg = LocalConfiguration.current
    val wide = (cfg.screenWidthDp >= 600 && cfg.screenWidthDp > cfg.screenHeightDp) || cfg.screenWidthDp >= 840
    // Telefonas horizontaliai: mažai aukščio – grotuvo skydelis kompaktiškas
    val compactPanel = wide && cfg.screenHeightDp < 480

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val byId = remember(stations) { stations.associateBy { it.id } }
    val visible = remember(stations, hiddenIds) { stations.filter { it.id !in hiddenIds } }
    val favStations = remember(favIds, byId, hiddenIds) {
        favIds.filter { it !in hiddenIds }.mapNotNull { byId[it] }
    }
    val hiddenStations = remember(stations, hiddenIds) { stations.filter { it.id in hiddenIds } }
    val shown = remember(tab, visible, favStations, query) {
        val base = if (tab == 0) favStations else visible
        if (query.isBlank()) base else base.filter { matchesQuery(it, query) }
    }

    BackHandler(enabled = searchOpen) {
        searchOpen = false
        query = ""
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    if (searchOpen) {
                        SearchField(query, onChange = { query = it })
                    } else {
                        Text("LT Radijas", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    if (searchOpen) {
                        IconButton(onClick = { searchOpen = false; query = "" }) {
                            Icon(Icons.Filled.Close, "Uždaryti paiešką")
                        }
                    } else {
                        IconButton(onClick = { searchOpen = true; reorder = false }) {
                            Icon(Icons.Filled.Search, "Ieškoti")
                        }
                    }
                    if (tab == 0 && favStations.size > 1 && !searchOpen) {
                        IconButton(onClick = { reorder = !reorder }) {
                            Icon(
                                if (reorder) Icons.Filled.Done else Icons.Filled.SwapVert,
                                if (reorder) "Baigti" else "Keisti tvarką",
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, "Meniu") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Pridėti savo stotį") },
                                leadingIcon = { Icon(Icons.Filled.Add, null) },
                                onClick = { menuOpen = false; showAdd = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Ekvalaizeris") },
                                leadingIcon = { Icon(Icons.Filled.Equalizer, null) },
                                onClick = { menuOpen = false; showEq = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Miego laikmatis") },
                                leadingIcon = { Icon(Icons.Filled.Bedtime, null) },
                                onClick = { menuOpen = false; showSleep = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Atnaujinti stočių adresus") },
                                leadingIcon = { Icon(Icons.Filled.Refresh, null) },
                                onClick = {
                                    menuOpen = false
                                    scope.launch {
                                        val ok = vm.refreshNow()
                                        snackbar.showSnackbar(
                                            if (ok) "Stočių adresai ir logotipai atnaujinti"
                                            else "Nepavyko atnaujinti – patikrinkite ryšį"
                                        )
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Paslėptos stotys (${hiddenStations.size})") },
                                leadingIcon = { Icon(Icons.Filled.VisibilityOff, null) },
                                onClick = { menuOpen = false; showHidden = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Neleisti sistemai stabdyti") },
                                leadingIcon = { Icon(Icons.Filled.BatteryAlert, null) },
                                onClick = { menuOpen = false; onOpenBatterySettings() },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!wide && player.stationId != null) {
                MiniPlayer(
                    state = player,
                    status = status,
                    onClick = { showPlayer = true },
                    onPlayPause = vm::togglePlayPause,
                    onNext = vm::next,
                )
            }
        },
    ) { padding ->
        val stationsPane: @Composable (Modifier, Boolean) -> Unit = { mod, grid ->
            Column(mod) {
                if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        text = { Text("Mėgstamos (${favStations.size})") },
                    )
                    Tab(
                        selected = tab == 1,
                        onClick = { tab = 1; reorder = false },
                        text = { Text("Visos stotys") },
                    )
                }
                val visibleFavIds = favStations.map { it.id }
                if (tab == 0 && favStations.isEmpty()) {
                    EmptyFavorites()
                } else if (shown.isEmpty()) {
                    CenterMessage("Nieko nerasta")
                } else if (grid && !reorder) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 140.dp),
                        contentPadding = PaddingValues(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(shown, key = { it.id }) { st ->
                            StationTile(
                                station = st,
                                isFavorite = st.id in visibleFavIds,
                                isCurrent = st.id == player.stationId,
                                isPlaying = st.id == player.stationId && player.isPlaying,
                                onClick = { vm.play(st) },
                                onLongClick = { editing = st },
                                onToggleFavorite = { vm.repo.toggleFavorite(st.id) },
                            )
                        }
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(shown, key = { it.id }) { st ->
                            val favIndex = visibleFavIds.indexOf(st.id)
                            StationRow(
                                station = st,
                                isFavorite = favIndex >= 0,
                                isCurrent = st.id == player.stationId,
                                isPlaying = st.id == player.stationId && player.isPlaying,
                                reorder = reorder && tab == 0,
                                canMoveUp = favIndex > 0,
                                canMoveDown = favIndex in 0 until visibleFavIds.lastIndex,
                                onClick = { vm.play(st) },
                                onLongClick = { editing = st },
                                onToggleFavorite = { vm.repo.toggleFavorite(st.id) },
                                onMoveUp = { vm.repo.moveFavorite(st.id, -1) },
                                onMoveDown = { vm.repo.moveFavorite(st.id, +1) },
                            )
                        }
                    }
                }
            }
        }

        if (wide) {
            Row(
                Modifier
                    .padding(padding)
                    .fillMaxSize()
            ) {
                stationsPane(Modifier.weight(0.6f).fillMaxHeight(), true)
                VerticalDivider()
                Surface(
                    tonalElevation = 2.dp,
                    modifier = Modifier.weight(0.4f).fillMaxHeight(),
                ) {
                    if (player.stationId == null) {
                        CenterMessage("Pasirinkite stotį")
                    } else if (compactPanel) {
                        CompactPlayerContent(
                            state = player,
                            status = status,
                            isFavorite = player.stationId in favIds,
                            sleepEndsAt = sleepEndsAt,
                            onPlayPause = vm::togglePlayPause,
                            onNext = vm::next,
                            onPrevious = vm::previous,
                            onToggleFavorite = { player.stationId?.let { vm.repo.toggleFavorite(it) } },
                            onSleep = { showSleep = true },
                            onEdit = { editing = byId[player.stationId] },
                            onEqualizer = { showEq = true },
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    } else {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val logo = minOf(maxWidth * 0.6f, maxHeight * 0.36f, 240.dp)
                            PlayerContent(
                                state = player,
                                status = status,
                                isFavorite = player.stationId in favIds,
                                sleepEndsAt = sleepEndsAt,
                                logoSize = logo,
                                onPlayPause = vm::togglePlayPause,
                                onNext = vm::next,
                                onPrevious = vm::previous,
                                onToggleFavorite = { player.stationId?.let { vm.repo.toggleFavorite(it) } },
                                onSleep = { showSleep = true },
                                onEdit = { editing = byId[player.stationId] },
                                onEqualizer = { showEq = true },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                            )
                        }
                    }
                }
            }
        } else {
            stationsPane(
                Modifier
                    .padding(padding)
                    .fillMaxSize(),
                false,
            )
        }
    }

    if (showEq) {
        EqualizerSheet(effects = vm.effects, onDismiss = { showEq = false })
    }

    if (!wide && showPlayer && player.stationId != null) {
        PlayerSheet(
            state = player,
            status = status,
            isFavorite = player.stationId in favIds,
            sleepEndsAt = sleepEndsAt,
            onDismiss = { showPlayer = false },
            onPlayPause = vm::togglePlayPause,
            onNext = vm::next,
            onPrevious = vm::previous,
            onToggleFavorite = { player.stationId?.let { vm.repo.toggleFavorite(it) } },
            onSleep = { showSleep = true },
            onEdit = { editing = byId[player.stationId] },
            onEqualizer = { showEq = true },
        )
    }

    if (showSleep) {
        SleepDialog(
            active = sleepEndsAt != null,
            onPick = { vm.setSleepTimer(it); showSleep = false },
            onDismiss = { showSleep = false },
        )
    }

    if (showAdd) {
        AddStationDialog(
            onAdd = { name, url ->
                vm.repo.addCustom(name, url)
                showAdd = false
                tab = 0
            },
            onDismiss = { showAdd = false },
        )
    }

    editing?.let { st ->
        EditStationDialog(
            station = st,
            currentOverride = vm.repo.overrideFor(st.id),
            onSave = { url -> vm.repo.setOverride(st.id, url); editing = null },
            onDelete = if (st.isCustom) ({ vm.repo.deleteCustom(st.id); editing = null }) else null,
            onHide = {
                vm.repo.setHidden(st.id, true)
                editing = null
                if (player.stationId == st.id) showPlayer = false
                scope.launch {
                    val res = snackbar.showSnackbar(
                        message = "„${st.name}“ paslėpta",
                        actionLabel = "Atšaukti",
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) vm.repo.setHidden(st.id, false)
                }
            },
            onDismiss = { editing = null },
        )
    }

    if (showHidden) {
        HiddenStationsDialog(
            stations = hiddenStations,
            onUnhide = { vm.repo.setHidden(it.id, false) },
            onDismiss = { showHidden = false },
        )
    }
}

// ---------------------------------------------------------------------
// Sąrašo elementai
// ---------------------------------------------------------------------

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text("Ieškoti stoties…") },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
private fun StationRow(
    station: Station,
    isFavorite: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    reorder: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    ListItem(
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = if (isCurrent) {
            ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        } else {
            ListItemDefaults.colors()
        },
        leadingContent = { StationLogo(station.name, station.logoUrl, 48.dp) },
        headlineContent = {
            Text(
                station.name,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            val info = listOf(station.genre, station.city).filter { it.isNotBlank() }.joinToString(" · ")
            val text = if (station.urls.isEmpty()) "$info · adresas dar nerastas" else info
            Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (reorder) {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(Icons.Filled.KeyboardArrowUp, "Aukštyn")
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(Icons.Filled.KeyboardArrowDown, "Žemyn")
                    }
                } else {
                    if (isPlaying) {
                        Icon(
                            Icons.Filled.GraphicEq, "Groja",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                            if (isFavorite) "Pašalinti iš mėgstamų" else "Į mėgstamas",
                            tint = if (isFavorite) Color(0xFFFDB913) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    )
}

@Composable
fun StationLogo(name: String, url: String?, size: Dp, modifier: Modifier = Modifier) {
    var loaded by remember(url) { mutableStateOf(false) }
    val sized = if (size != Dp.Unspecified) Modifier.size(size) else Modifier
    BoxWithConstraints(
        modifier = modifier
            .then(sized)
            .clip(RoundedCornerShape(if (size != Dp.Unspecified) size / 5 else 16.dp))
            .background(colorFor(name)),
        contentAlignment = Alignment.Center,
    ) {
        if (!loaded) {
            Text(
                initials(name),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (maxWidth.value / 2.6f).sp,
            )
        }
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { loaded = true },
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (loaded) Modifier.background(Color.White) else Modifier),
            )
        }
    }
}

/** Plytelė plačiam ekranui – didelis logotipas, lengva paspausti ir automobilyje. */
@Composable
private fun StationTile(
    station: Station,
    isFavorite: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .padding(6.dp)
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                StationLogo(
                    station.name, station.logoUrl, Dp.Unspecified,
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(36.dp)
                        .background(Color.Black.copy(alpha = 0.35f), CircleShape),
                ) {
                    Icon(
                        if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        if (isFavorite) "Pašalinti iš mėgstamų" else "Į mėgstamas",
                        tint = if (isFavorite) Color(0xFFFDB913) else Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (isPlaying) {
                    Icon(
                        Icons.Filled.GraphicEq, "Groja",
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .padding(4.dp)
                            .size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                station.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                station.genre,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyFavorites() {
    CenterMessage("Mėgstamų stočių dar nėra.\nSkiltyje „Visos stotys“ spauskite ☆ prie stoties.")
}

@Composable
private fun CenterMessage(text: String) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------
// Grotuvas
// ---------------------------------------------------------------------

@Composable
private fun MiniPlayer(
    state: PlayerUiState,
    status: String?,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StationLogo(state.stationName.orEmpty(), state.logoUrl, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    state.stationName.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle(state, status),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
            }
            if (state.isBuffering && state.playWhenReady) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            }
            IconButton(onClick = onPlayPause) {
                Icon(
                    if (state.playWhenReady) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (state.playWhenReady) "Pauzė" else "Groti",
                )
            }
            IconButton(onClick = onNext) { Icon(Icons.Filled.SkipNext, "Kita mėgstama") }
        }
    }
}

private fun subtitle(state: PlayerUiState, status: String?): String = when {
    status != null -> status
    state.isBuffering && state.playWhenReady -> "Jungiamasi…"
    !state.song.isNullOrBlank() -> state.song
    state.isPlaying -> "Tiesioginis eteris"
    else -> "Sustabdyta"
}

@Composable
private fun PlayerSheet(
    state: PlayerUiState,
    status: String?,
    isFavorite: Boolean,
    sleepEndsAt: Long?,
    onDismiss: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSleep: () -> Unit,
    onEdit: () -> Unit,
    onEqualizer: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        PlayerContent(
            state = state,
            status = status,
            isFavorite = isFavorite,
            sleepEndsAt = sleepEndsAt,
            logoSize = 180.dp,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onPrevious = onPrevious,
            onToggleFavorite = onToggleFavorite,
            onSleep = onSleep,
            onEdit = onEdit,
            onEqualizer = onEqualizer,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
        )
    }
}

/** Grotuvo turinys – naudojamas apatiniame lange (telefonas vertikaliai) ir dešiniame skydelyje (platus ekranas). */
@Composable
private fun PlayerContent(
    state: PlayerUiState,
    status: String?,
    isFavorite: Boolean,
    sleepEndsAt: Long?,
    logoSize: Dp,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSleep: () -> Unit,
    onEdit: () -> Unit,
    onEqualizer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val remaining = rememberRemaining(sleepEndsAt)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        StationLogo(state.stationName.orEmpty(), state.logoUrl, logoSize)
        Spacer(Modifier.height(16.dp))
        Text(
            state.stationName.orEmpty(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle(state, status),
            style = MaterialTheme.typography.titleMedium,
            color = if (status != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.basicMarquee(),
        )
        Spacer(Modifier.height(24.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.SkipPrevious, "Ankstesnė mėgstama", Modifier.size(36.dp))
            }
            Box(contentAlignment = Alignment.Center) {
                FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(84.dp)) {
                    Icon(
                        if (state.playWhenReady) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (state.playWhenReady) "Pauzė" else "Groti",
                        Modifier.size(44.dp),
                    )
                }
                if (state.isBuffering && state.playWhenReady) {
                    CircularProgressIndicator(Modifier.size(92.dp), strokeWidth = 3.dp)
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.SkipNext, "Kita mėgstama", Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            SheetAction(
                icon = {
                    Icon(
                        if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder, null,
                        tint = if (isFavorite) Color(0xFFFDB913) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                label = if (isFavorite) "Mėgstama" else "Į mėgstamas",
                onClick = onToggleFavorite,
            )
            SheetAction(
                icon = { Icon(Icons.Filled.Equalizer, null) },
                label = "Garsas",
                onClick = onEqualizer,
            )
            SheetAction(
                icon = { Icon(Icons.Filled.Bedtime, null) },
                label = remaining?.let { formatRemaining(it) } ?: "Laikmatis",
                onClick = onSleep,
            )
            SheetAction(
                icon = { Icon(Icons.Filled.Edit, null) },
                label = "Adresas",
                onClick = onEdit,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** Telefonui horizontaliai: logotipas šalia pavadinimo, mažesni mygtukai – viskas telpa į ~300 dp aukščio. */
@Composable
private fun CompactPlayerContent(
    state: PlayerUiState,
    status: String?,
    isFavorite: Boolean,
    sleepEndsAt: Long?,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSleep: () -> Unit,
    onEdit: () -> Unit,
    onEqualizer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val remaining = rememberRemaining(sleepEndsAt)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            StationLogo(state.stationName.orEmpty(), state.logoUrl, 64.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    state.stationName.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle(state, status),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (status != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.SkipPrevious, "Ankstesnė mėgstama", Modifier.size(30.dp))
            }
            Box(contentAlignment = Alignment.Center) {
                FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(60.dp)) {
                    Icon(
                        if (state.playWhenReady) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (state.playWhenReady) "Pauzė" else "Groti",
                        Modifier.size(32.dp),
                    )
                }
                if (state.isBuffering && state.playWhenReady) {
                    CircularProgressIndicator(Modifier.size(66.dp), strokeWidth = 3.dp)
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.SkipNext, "Kita mėgstama", Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    if (isFavorite) "Pašalinti iš mėgstamų" else "Į mėgstamas",
                    tint = if (isFavorite) Color(0xFFFDB913) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onEqualizer) { Icon(Icons.Filled.Equalizer, "Ekvalaizeris") }
            if (remaining != null) {
                TextButton(onClick = onSleep) {
                    Icon(Icons.Filled.Bedtime, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(formatRemaining(remaining), style = MaterialTheme.typography.labelMedium)
                }
            } else {
                IconButton(onClick = onSleep) { Icon(Icons.Filled.Bedtime, "Miego laikmatis") }
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Stoties adresas") }
        }
    }
}

@Composable
private fun SheetAction(icon: @Composable () -> Unit, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        icon()
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun rememberRemaining(endsAt: Long?): Long? {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(endsAt) {
        while (endsAt != null) {
            now = SystemClock.elapsedRealtime()
            delay(1_000)
        }
    }
    return endsAt?.let { max(0L, it - now) }
}

private fun formatRemaining(ms: Long): String {
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

// ---------------------------------------------------------------------
// Dialogai
// ---------------------------------------------------------------------

@Composable
private fun SleepDialog(active: Boolean, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    val options = listOf(15, 30, 45, 60, 90, 120)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Miego laikmatis") },
        text = {
            Column {
                options.forEach { min ->
                    Text(
                        "$min min",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(min) }
                            .padding(vertical = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        },
        confirmButton = {
            if (active) TextButton(onClick = { onPick(null) }) { Text("Išjungti laikmatį") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Atšaukti") } },
    )
}

@Composable
private fun AddStationDialog(onAdd: (String, String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    val valid = name.isNotBlank() && url.trim().startsWith("http")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nauja stotis") },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Pavadinimas") }, singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = url, onValueChange = { url = it },
                    label = { Text("Srauto adresas (http…)") }, singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tinka tiesioginis mp3 / aac srautas, .m3u8, .pls ar .m3u nuoroda.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name, url) }, enabled = valid) { Text("Pridėti") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Atšaukti") } },
    )
}

@Composable
private fun EditStationDialog(
    station: Station,
    currentOverride: String?,
    onSave: (String?) -> Unit,
    onDelete: (() -> Unit)?,
    onHide: () -> Unit,
    onDismiss: () -> Unit,
) {
    var url by remember(station.id) { mutableStateOf(currentOverride ?: station.urls.firstOrNull().orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(station.name) },
        text = {
            Column {
                Text(
                    "Jei stotis negroja, įrašykite veikiantį srauto adresą. " +
                        "Jis bus bandomas pirmas.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = url, onValueChange = { url = it },
                    label = { Text("Srauto adresas") },
                )
                if (station.urls.size > 1) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Atsarginių adresų: ${station.urls.size - 1}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onHide) {
                    Icon(Icons.Filled.VisibilityOff, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Slėpti stotį iš sąrašo")
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Ištrinti stotį", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(url.trim().takeIf { it.startsWith("http") }) },
            ) { Text("Išsaugoti") }
        },
        dismissButton = {
            if (currentOverride != null && !station.isCustom) {
                TextButton(onClick = { onSave(null) }) { Text("Atkurti numatytą") }
            } else {
                TextButton(onClick = onDismiss) { Text("Atšaukti") }
            }
        },
    )
}

@Composable
private fun HiddenStationsDialog(
    stations: List<Station>,
    onUnhide: (Station) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paslėptos stotys") },
        text = {
            if (stations.isEmpty()) {
                Text(
                    "Paslėptų stočių nėra. Stotį paslėpti galite ilgai ją palaikę sąraše.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                LazyColumn {
                    items(stations, key = { it.id }) { st ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        ) {
                            StationLogo(st.name, st.logoUrl, 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(st.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = { onUnhide(st) }) {
                                Icon(Icons.Filled.Visibility, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Rodyti")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Uždaryti") } },
    )
}

@Composable
private fun EqualizerSheet(effects: AudioEffects, onDismiss: () -> Unit) {
    val settings by effects.settings.collectAsStateWithLifecycle()
    val info by effects.info.collectAsStateWithLifecycle()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ekvalaizeris", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Switch(checked = settings.enabled, onCheckedChange = { effects.setEnabled(it) })
            }
            val inf = info
            if (inf == null) {
                Spacer(Modifier.height(16.dp))
                Text(
                    "Paleiskite bet kurią stotį – tada bus galima reguliuoti garsą.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
            } else {
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = settings.preset == -1,
                        onClick = {},
                        label = { Text("Mano") },
                    )
                    inf.presets.forEachIndexed { i, name ->
                        FilterChip(
                            selected = settings.preset == i,
                            onClick = { effects.selectPreset(i) },
                            label = { Text(name) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                inf.bandsHz.forEachIndexed { i, hz ->
                    val level = settings.levelsMb.getOrElse(i) { 0 }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatHz(hz), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(64.dp))
                        Slider(
                            value = level.toFloat(),
                            onValueChange = { effects.setBandLevel(i, it.roundToInt()) },
                            valueRange = inf.minMb.toFloat()..inf.maxMb.toFloat(),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "%+d dB".format(level / 100),
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(56.dp),
                        )
                    }
                }
                if (inf.bassSupported) {
                    Spacer(Modifier.height(8.dp))
                    Text("Žemųjų dažnių stiprinimas", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Slider(
                            value = settings.bass.toFloat(),
                            onValueChange = { effects.setBass(it.roundToInt()) },
                            valueRange = 0f..1000f,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${settings.bass / 10} %",
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(56.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { effects.reset() }) { Text("Atstatyti į plokščią") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun formatHz(hz: Int): String =
    if (hz >= 1000) "%.1f kHz".format(hz / 1000f).replace(".0 ", " ").replace(",0 ", " ") else "$hz Hz"

// ---------------------------------------------------------------------
// Pagalbinės funkcijos
// ---------------------------------------------------------------------

private val logoColors = listOf(
    Color(0xFF006A44), Color(0xFFC1272D), Color(0xFF1565C0), Color(0xFF6A1B9A),
    Color(0xFFEF6C00), Color(0xFF00838F), Color(0xFF5D4037), Color(0xFF2E7D32),
)

private fun colorFor(name: String): Color = logoColors[Math.floorMod(name.hashCode(), logoColors.size)]

private fun initials(name: String): String =
    name.split(' ', '-')
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { w -> w.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() }
        .joinToString("")
        .ifEmpty { "♪" }

private fun plain(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

private fun matchesQuery(st: Station, query: String): Boolean {
    val q = plain(query.trim())
    return plain(st.name).contains(q) || plain(st.genre).contains(q) || plain(st.city).contains(q)
}
