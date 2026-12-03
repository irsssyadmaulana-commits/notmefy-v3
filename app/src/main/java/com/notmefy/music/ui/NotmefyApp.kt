package com.notmefy.music.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.notmefy.music.model.MoodTile
import com.notmefy.music.model.Track

// Midnight Sapphire & Electric Cobalt Theme Palette
val MidnightBg = Color(0xFF060B14)
val NavySurface = Color(0xFF0D1626)
val NavyElevated = Color(0xFF132038)
val NavyBorder = Color(0xFF1E3256)
val ElectricBlue = Color(0xFF3B82F6)
val SkyCyan = Color(0xFF38BDF8)
val TextPrimary = Color(0xFFF8FAFC)
val TextMuted = Color(0xFF94A3B8)

@Composable
fun NotmefyApp(viewModel: NotmefyViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showFullPlayer by remember { mutableStateOf(false) }

    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isBuffering by viewModel.isBuffering.collectAsState()
    val pos by viewModel.positionMs.collectAsState()
    val dur by viewModel.durationMs.collectAsState()
    val likedTracks by viewModel.likedTracks.collectAsState()

    if (showFullPlayer && currentTrack != null) {
        FullPlayerScreen(
            viewModel = viewModel,
            onDismiss = { showFullPlayer = false }
        )
        return
    }

    Scaffold(
        containerColor = MidnightBg,
        bottomBar = {
            Column(modifier = Modifier.background(MidnightBg)) {
                currentTrack?.let { track ->
                    val progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    val isLiked = likedTracks.any { it.id == track.id }
                    FloatingBlueMiniPlayer(
                        track = track,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        progress = progress,
                        isLiked = isLiked,
                        onToggleLike = { viewModel.toggleLike(track) },
                        onTogglePlay = { viewModel.togglePlayPause() },
                        onNext = { viewModel.playNext() },
                        onExpand = { showFullPlayer = true }
                    )
                }
                NavigationBar(
                    containerColor = Color(0xFF080E1A),
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                        label = { Text("Discover") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SkyCyan,
                            selectedTextColor = SkyCyan,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                            indicatorColor = ElectricBlue.copy(alpha = 0.22f)
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                        label = { Text("Search") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SkyCyan,
                            selectedTextColor = SkyCyan,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                            indicatorColor = ElectricBlue.copy(alpha = 0.22f)
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = "Library") },
                        label = { Text("Library & EQ") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SkyCyan,
                            selectedTextColor = SkyCyan,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                            indicatorColor = ElectricBlue.copy(alpha = 0.22f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                0 -> DiscoverHomeScreen(viewModel)
                1 -> MoodSearchScreen(viewModel)
                2 -> LibraryAndEqualizerScreen(viewModel)
            }
        }
    }
}

@Composable
fun DiscoverHomeScreen(viewModel: NotmefyViewModel) {
    val shelves by viewModel.shelves.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()

    val quickMixTracks = remember(shelves) {
        shelves.flatMap { it.tracks }.distinctBy { it.id }.take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Top Header with Electric Blue Pill Refresh
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                Brush.linearGradient(listOf(ElectricBlue, SkyCyan))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MidnightBg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Notmefy",
                            color = TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = syncStatus,
                            color = SkyCyan,
                            fontSize = 11.sp
                        )
                    }
                }
                Surface(
                    onClick = { viewModel.autoRefreshCatalog() },
                    shape = CircleShape,
                    color = NavyElevated,
                    border = BorderStroke(1.dp, NavyBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = SkyCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isSyncing) "Syncing" else "Refresh",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 2-Column Compact Quick Grid (Distinct Blue Glass Cards)
        if (quickMixTracks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickMixTracks.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { track ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(NavySurface)
                                        .border(1.dp, NavyBorder, RoundedCornerShape(10.dp))
                                        .clickable { viewModel.playTrack(track, quickMixTracks) },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = track.thumbnailUrl,
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(54.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = track.title,
                                        color = TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Featured Electric Blue Daily Auto-Mix Banner
        if (quickMixTracks.isNotEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF1D4ED8), Color(0xFF0284C7))
                            )
                        )
                        .clickable {
                            viewModel.playTrack(quickMixTracks.first(), quickMixTracks)
                        }
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "DAILY AUTO MIX",
                                color = Color(0xFFBAE6FD),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Non-Stop Smart Radio",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                "Zero ads • Unlimited skips • Hi-Fi stream",
                                color = Color(0xFFE0F2FE),
                                fontSize = 12.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "Play Mix",
                                tint = Color(0xFF1D4ED8),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }

        if (isSyncing && shelves.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = SkyCyan)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Loading live music feed...",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        items(shelves) { shelf ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = shelf.title,
                            color = TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = shelf.subtitle,
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(shelf.tracks) { track ->
                        BlueTrackCard(
                            track = track,
                            onClick = { viewModel.playTrack(track, shelf.tracks) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BlueTrackCard(track: Track, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(152.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(NavySurface)
            .border(1.dp, NavyBorder, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(10.dp)
    ) {
        Box {
            AsyncImage(
                model = track.thumbnailUrl,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(ElectricBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = track.title,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            color = TextMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MoodSearchScreen(viewModel: NotmefyViewModel) {
    var query by remember { mutableStateOf("") }
    val results by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()

    val moods = remember {
        listOf(
            MoodTile("Indo Hits", "Lagu Pop Indonesia Terbaru Hits", 0xFF1D4ED8, 0xFF0EA5E9),
            MoodTile("Chill & Lo-Fi", "Lofi Chill Beats Study Relax", 0xFF0F766E, 0xFF0284C7),
            MoodTile("DJ & Remix", "DJ Remix Viral Full Bass", 0xFF3730A3, 0xFF2563EB),
            MoodTile("Sad & Acoustic", "Lagu Galau Akustik Indonesia", 0xFF1E3A8A, 0xFF38BDF8),
            MoodTile("Global Top 50", "Top Global Hits Songs", 0xFF0369A1, 0xFF1D4ED8),
            MoodTile("Jawa & Koplo", "Lagu Jawa Populer Terbaru", 0xFF1E40AF, 0xFF06B6D4)
        )
    }

    LaunchedEffect(query) {
        if (query.length >= 2) {
            kotlinx.coroutines.delay(400L)
            viewModel.search(query)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            "Search",
            color = TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search songs, artists, or lyrics...", color = TextMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SkyCyan) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = TextMuted)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SkyCyan,
                unfocusedBorderColor = NavyBorder,
                focusedContainerColor = NavySurface,
                unfocusedContainerColor = NavySurface,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            )
        )
        Spacer(Modifier.height(14.dp))

        if (isSearching) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                color = SkyCyan,
                trackColor = NavyElevated
            )
            Spacer(Modifier.height(10.dp))
        }

        if (query.isBlank() && results.isEmpty()) {
            Text(
                "Browse Moods & Genres",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(moods) { mood ->
                    Box(
                        modifier = Modifier
                            .height(84.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(mood.startColorHex), Color(mood.endColorHex))
                                )
                            )
                            .clickable {
                                query = mood.title
                                viewModel.search(mood.query)
                            }
                            .padding(14.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Text(
                            text = mood.title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results) { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NavySurface)
                            .border(1.dp, NavyBorder, RoundedCornerShape(12.dp))
                            .clickable { viewModel.playTrack(track, results) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = track.thumbnailUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                track.title,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${track.artist} • ${track.durationText}",
                                color = TextMuted,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(ElectricBlue.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = SkyCyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryAndEqualizerScreen(viewModel: NotmefyViewModel) {
    val likedTracks by viewModel.likedTracks.collectAsState()
    val eqState by viewModel.eqState.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                "Your Library & Audio Studio",
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        // Liked Songs Section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NavySurface),
                border = BorderStroke(1.dp, NavyBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = SkyCyan)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Liked Songs (${likedTracks.size})",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (likedTracks.isNotEmpty()) {
                            TextButton(
                                onClick = { viewModel.playTrack(likedTracks.first(), likedTracks) }
                            ) {
                                Text("Play All", color = SkyCyan, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (likedTracks.isEmpty()) {
                        Text(
                            "Tap the heart icon on any song to save it to your offline library.",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    } else {
                        likedTracks.take(8).forEach { track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NavyElevated)
                                    .clickable { viewModel.playTrack(track, likedTracks) }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = track.thumbnailUrl,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(6.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, color = TextPrimary, fontSize = 13.sp, maxLines = 1)
                                    Text(track.artist, color = TextMuted, fontSize = 11.sp, maxLines = 1)
                                }
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = SkyCyan)
                            }
                        }
                    }
                }
            }
        }

        // 5-Band Hardware Equalizer & Bass Boost
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NavySurface),
                border = BorderStroke(1.dp, NavyBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "5-Band Hardware Equalizer",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val presets = mapOf(
                            "Flat" to listOf<Short>(0, 0, 0, 0, 0),
                            "Bass" to listOf<Short>(650, 420, 0, 100, 200),
                            "Vocal" to listOf<Short>(-200, 120, 520, 420, 120),
                            "Club" to listOf<Short>(520, 320, -100, 320, 520)
                        )
                        presets.forEach { (name, levels) ->
                            FilterChip(
                                selected = eqState.presetName == name,
                                onClick = { viewModel.applyEqPreset(name, levels) },
                                label = { Text(name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue,
                                    selectedLabelColor = Color.White,
                                    labelColor = TextMuted
                                )
                            )
                        }
                    }

                    val labels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
                    eqState.bandLevelsMb.forEachIndexed { idx, level ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                labels[idx],
                                color = TextMuted,
                                modifier = Modifier.width(56.dp),
                                fontSize = 12.sp
                            )
                            Slider(
                                value = level.toFloat(),
                                onValueChange = { viewModel.updateEqBand(idx, it.toInt().toShort()) },
                                valueRange = -1000f..1000f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = SkyCyan,
                                    activeTrackColor = ElectricBlue,
                                    inactiveTrackColor = NavyElevated
                                )
                            )
                        }
                    }

                    Text(
                        "Dynamic Bass Boost: ${eqState.bassBoostStrength / 10}%",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = eqState.bassBoostStrength.toFloat(),
                        onValueChange = { viewModel.updateBassBoost(it.toInt().toShort()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = SkyCyan,
                            activeTrackColor = ElectricBlue,
                            inactiveTrackColor = NavyElevated
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingBlueMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: Float,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF0F1D36), Color(0xFF15284A))
                )
            )
            .border(1.dp, Color(0xFF2563EB).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .clickable { onExpand() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = track.thumbnailUrl,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track.title,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (isBuffering) "Buffering HD audio..." else track.artist,
                    color = if (isBuffering) SkyCyan else TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
            IconButton(onClick = onToggleLike) {
                Icon(
                    if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) SkyCyan else TextMuted
                )
            }
            IconButton(onClick = onTogglePlay) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = SkyCyan,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        if (isPlaying) Icons.Rounded.PauseCircleFilled else Icons.Rounded.PlayCircleFilled,
                        contentDescription = "Play/Pause",
                        tint = SkyCyan,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextPrimary)
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(2.5.dp),
            color = SkyCyan,
            trackColor = Color.Transparent
        )
    }
}

@Composable
fun FullPlayerScreen(viewModel: NotmefyViewModel, onDismiss: () -> Unit) {
    val track by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isBuffering by viewModel.isBuffering.collectAsState()
    val qualityLabel by viewModel.streamQualityLabel.collectAsState()
    val pos by viewModel.positionMs.collectAsState()
    val dur by viewModel.durationMs.collectAsState()
    val lyrics by viewModel.lyrics.collectAsState()
    val shuffle by viewModel.smartShuffle.collectAsState()
    val repeatOne by viewModel.repeatOne.collectAsState()
    val likedTracks by viewModel.likedTracks.collectAsState()

    val current = track ?: return
    val isLiked = likedTracks.any { it.id == current.id }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E2954), Color(0xFF081224), MidnightBg)
                )
            )
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = TextPrimary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NOW PLAYING", color = SkyCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(qualityLabel, color = TextMuted, fontSize = 10.sp)
            }
            IconButton(onClick = { viewModel.toggleLike(current) }) {
                Icon(
                    if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) SkyCyan else TextPrimary
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        AsyncImage(
            model = current.thumbnailUrl,
            contentDescription = current.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(220.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, SkyCyan.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
        )
        Spacer(Modifier.height(16.dp))
        Text(
            current.title,
            color = TextPrimary,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(current.artist, color = TextMuted, fontSize = 14.sp)

        Spacer(Modifier.height(8.dp))
        Slider(
            value = pos.toFloat().coerceIn(0f, dur.toFloat()),
            onValueChange = { viewModel.seekTo(it.toLong()) },
            valueRange = 0f..dur.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = SkyCyan,
                activeTrackColor = ElectricBlue,
                inactiveTrackColor = NavyElevated
            )
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(pos), color = TextMuted, fontSize = 11.sp)
            Text(formatMs(dur), color = TextMuted, fontSize = 11.sp)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.toggleSmartShuffle() }) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Zero-Repeat Shuffle",
                    tint = if (shuffle) SkyCyan else TextMuted
                )
            }
            IconButton(onClick = { viewModel.playPrevious() }) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = TextPrimary, modifier = Modifier.size(36.dp))
            }
            IconButton(
                onClick = { viewModel.togglePlayPause() },
                modifier = Modifier
                    .size(64.dp)
                    .background(Brush.linearGradient(listOf(ElectricBlue, SkyCyan)), CircleShape)
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MidnightBg,
                        strokeWidth = 3.dp
                    )
                } else {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = MidnightBg,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            IconButton(onClick = { viewModel.playNext() }) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextPrimary, modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = { viewModel.toggleRepeatOne() }) {
                Icon(
                    if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (repeatOne) SkyCyan else TextMuted
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(NavySurface.copy(alpha = 0.85f))
                .border(1.dp, NavyBorder, RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Column {
                Text(
                    "SYNCED BILINGUAL LYRICS",
                    color = SkyCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    if (lyrics.isEmpty()) {
                        item {
                            Text(
                                "Instrumental or lyrics unavailable for this track.",
                                color = TextMuted,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        items(lyrics) { line ->
                            val isActive = pos >= line.timeMs && pos < line.timeMs + 4500L
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.seekTo(line.timeMs) }
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(
                                    text = line.originalText,
                                    color = if (isActive) SkyCyan else TextPrimary,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 15.sp
                                )
                                line.translatedText?.let { tr ->
                                    if (tr != line.originalText) {
                                        Text(tr, color = TextMuted, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%d:%02d".format(m, s)
}
