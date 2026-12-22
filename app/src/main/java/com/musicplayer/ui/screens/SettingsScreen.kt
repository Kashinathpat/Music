package com.musicplayer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.musicplayer.AudioFolder
import com.musicplayer.BuildConfig
import com.musicplayer.MusicViewModel
import com.musicplayer.ThemeMode
import com.musicplayer.ui.components.AppIcons
import com.musicplayer.ui.components.PlainIconButton
import com.musicplayer.ui.theme.AppMotion
import com.musicplayer.ui.theme.AppType
import com.musicplayer.ui.theme.LocalMusicTokens
import com.musicplayer.ui.theme.MorphShapes
import com.musicplayer.ui.theme.rememberReducedMotion

@Composable
fun SettingsScreen(
    viewModel: MusicViewModel,
    onBack: () -> Unit
) {
    val tokens = LocalMusicTokens.current
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()

    var eggAngle by remember { mutableFloatStateOf(0f) }
    val animatedEggAngle by animateFloatAsState(
        targetValue = eggAngle,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.softSpin(),
        label = "egg_spin"
    )

    val cookieShape = remember { MorphShapes.staticShape(MorphShapes.cookie9) }
    val cloverShape = remember { MorphShapes.staticShape(MorphShapes.clover) }
    val flowerShape = remember { MorphShapes.staticShape(MorphShapes.flower) }
    val burstShape = remember { MorphShapes.staticShape(MorphShapes.burst) }
    val pentShape = remember { MorphShapes.staticShape(MorphShapes.pent) }
    var foldersExpanded by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topScrimAlpha by remember(density) {
        derivedStateOf {
            ((scrollState.value / density.density) / 60f).coerceIn(0f, 1f)
        }
    }

    val themeSubtitle = when (viewModel.themeMode) {
        ThemeMode.SYSTEM -> "Matches your phone"
        ThemeMode.LIGHT -> "Always light"
        ThemeMode.DARK -> "Always dark"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.surface)
            // Block empty-space taps from leaking through to the Library underneath
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, top = 0.dp, bottom = 40.dp)
        ) {
        // Stacked header matching `.shead`
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            PlainIconButton(
                icon = AppIcons.Back,
                contentDescription = "Back",
                tint = tokens.on,
                onClick = onBack
            )

            Text(
                text = "Settings",
                style = AppType.screenTitle,
                color = tokens.on,
                modifier = Modifier.graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
            )
        }

        // Appearance section
        Text(
            text = "Appearance",
            style = AppType.sectionLabel,
            color = tokens.pri,
            modifier = Modifier
                .padding(start = 14.dp, top = 14.dp, bottom = 10.dp)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        )

        // Card 1: Dynamic color
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                .background(tokens.c1)
                .toggleable(
                    value = viewModel.dynamic,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Switch,
                    onValueChange = { viewModel.updateDynamic(context, it) }
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShapeBadge(
                shape = cookieShape,
                icon = AppIcons.Palette,
                bg = tokens.sec,
                fg = tokens.onSec
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Dynamic color",
                    style = AppType.cardTitle,
                    color = tokens.on
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Colors follow the album art",
                    style = AppType.cardSub,
                    color = tokens.on2
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            ExpressiveSwitch(
                checked = viewModel.dynamic
            )
        }

        Spacer(modifier = Modifier.height(3.dp))

        // Card 2: Theme segmented pills
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(tokens.c1)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShapeBadge(
                    shape = cloverShape,
                    icon = AppIcons.Dark,
                    bg = tokens.sec,
                    fg = tokens.onSec
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Theme",
                        style = AppType.cardTitle,
                        color = tokens.on
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = themeSubtitle,
                        style = AppType.cardSub,
                        color = tokens.on2
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            ThemeModePillGroup(
                selectedMode = viewModel.themeMode,
                onSelect = { viewModel.updateThemeMode(context, it) }
            )
        }

        // Library section
        Text(
            text = "Library",
            style = AppType.sectionLabel,
            color = tokens.pri,
            modifier = Modifier
                .padding(start = 14.dp, top = 26.dp, bottom = 10.dp)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        )

        val minDurSubtitle = when (viewModel.minDurationSec) {
            0 -> "Show all audio"
            120 -> "Hide clips under 2 min"
            else -> "Hide clips under ${viewModel.minDurationSec} sec"
        }

        // Card 1: Minimum length filter
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                .background(tokens.c1)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShapeBadge(
                    shape = flowerShape,
                    icon = AppIcons.Timer,
                    bg = tokens.sec,
                    fg = tokens.onSec
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Minimum length",
                        style = AppType.cardTitle,
                        color = tokens.on
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = minDurSubtitle,
                        style = AppType.cardSub,
                        color = tokens.on2
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            MinDurationPillGroup(
                selectedSeconds = viewModel.minDurationSec,
                onSelect = { viewModel.updateMinDuration(context, it) }
            )
        }

        Spacer(modifier = Modifier.height(3.dp))

        // Card 2: Excluded folders filter
        val hiddenCount = viewModel.excludedFolders.size
        val foldersSubtitle = when {
            hiddenCount == 1 -> "1 folder hidden"
            hiddenCount > 1 -> "$hiddenCount folders hidden"
            viewModel.availableFolders.isEmpty() -> "No audio folders found yet"
            else -> "No folders hidden"
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(tokens.c1)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button
                    ) { foldersExpanded = !foldersExpanded }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShapeBadge(
                    shape = burstShape,
                    icon = AppIcons.Folder,
                    bg = tokens.sec,
                    fg = tokens.onSec
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Excluded folders",
                        style = AppType.cardTitle,
                        color = tokens.on
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = foldersSubtitle,
                        style = AppType.cardSub,
                        color = tokens.on2
                    )
                }

                Icon(
                    imageVector = AppIcons.Down,
                    contentDescription = if (foldersExpanded) "Collapse folders" else "Expand folders",
                    tint = tokens.on2,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = if (foldersExpanded) 180f else 0f }
                )
            }

            AnimatedVisibility(
                visible = foldersExpanded,
                enter = expandVertically(if (reducedMotion) tween(0) else AppMotion.softEnter()),
                exit = shrinkVertically(tween(if (reducedMotion) 0 else 220))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (viewModel.availableFolders.isEmpty()) {
                        Text(
                            text = "Copy music into your phone and scan to filter folders.",
                            style = AppType.cardSub,
                            color = tokens.on2,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    } else {
                        viewModel.availableFolders.forEach { folder ->
                            val isExcluded = folder.path in viewModel.excludedFolders
                            ExcludedFolderRow(
                                folder = folder,
                                excluded = isExcluded,
                                onToggle = { viewModel.toggleExcludedFolder(context, folder.path) }
                            )
                        }
                    }
                }
            }
        }

        // About section
        Text(
            text = "About",
            style = AppType.sectionLabel,
            color = tokens.pri,
            modifier = Modifier
                .padding(start = 14.dp, top = 26.dp, bottom = 10.dp)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(tokens.c1)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button
                ) { eggAngle += 360f }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.graphicsLayer { rotationZ = animatedEggAngle }) {
                ShapeBadge(
                    shape = pentShape,
                    icon = AppIcons.Info,
                    bg = tokens.sec,
                    fg = tokens.onSec
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Text(
                text = "Version",
                style = AppType.cardTitle,
                color = tokens.on,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = BuildConfig.VERSION_NAME,
                style = AppType.cardTitle,
                color = tokens.on2
            )
        }
        }

        if (topScrimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusTop + 20.dp)
                    .graphicsLayer { alpha = topScrimAlpha }
                    .background(
                        Brush.verticalGradient(
                            0.0f to tokens.surface,
                            0.55f to tokens.surface.copy(alpha = 0.85f),
                            1.0f to Color.Transparent
                        )
                    )
            )
        }
    }
}

@Composable
private fun ShapeBadge(
    shape: androidx.compose.ui.graphics.Shape,
    icon: ImageVector,
    bg: Color,
    fg: Color
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(shape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun ExpressiveSwitch(
    checked: Boolean,
    pressed: Boolean = false
) {
    val tokens = LocalMusicTokens.current
    val reducedMotion = rememberReducedMotion()

    val trackColor by animateColorAsState(
        targetValue = if (checked) tokens.pri else Color.Transparent,
        animationSpec = tween(if (reducedMotion) 0 else 250),
        label = "sw_track"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) tokens.pri else tokens.on2,
        animationSpec = tween(if (reducedMotion) 0 else 250),
        label = "sw_border"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) tokens.onPri else tokens.on2,
        animationSpec = tween(if (reducedMotion) 0 else 250),
        label = "sw_thumb"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (checked) 24.dp else 16.dp,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springSwitch(),
        label = "sw_size"
    )
    val thumbOffsetX by animateDpAsState(
        targetValue = if (checked) 27.dp else 9.dp,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springSwitch(),
        label = "sw_x"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (pressed) 1.2f else 1f,
        animationSpec = if (reducedMotion) tween(0) else AppMotion.springSwitch(),
        label = "sw_scale"
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 180),
        label = "sw_check"
    )

    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(trackColor)
            .border(2.dp, borderColor, RoundedCornerShape(17.dp)),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffsetX)
                .size(thumbSize.coerceAtLeast(0.dp))
                .graphicsLayer {
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .clip(CircleShape)
                .background(thumbColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AppIcons.Check,
                contentDescription = null,
                tint = tokens.pri,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { alpha = checkAlpha }
            )
        }
    }
}

@Composable
private fun ThemeModePillGroup(
    selectedMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit
) {
    val tokens = LocalMusicTokens.current
    val reducedMotion = rememberReducedMotion()
    val items = listOf(
        Triple(ThemeMode.SYSTEM, "System", AppIcons.Auto),
        Triple(ThemeMode.LIGHT, "Light", AppIcons.Light),
        Triple(ThemeMode.DARK, "Dark", AppIcons.Dark)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        items.forEachIndexed { index, (mode, label, icon) ->
            val selected = mode == selectedMode
            val isFirst = index == 0
            val isLast = index == items.lastIndex

            val weight by animateFloatAsState(
                targetValue = if (selected) 1.35f else 1f,
                animationSpec = if (reducedMotion) tween(0) else AppMotion.springControls(),
                label = "pill_w_$index"
            )
            val startR by animateDpAsState(
                targetValue = if (selected || isFirst) 23.dp else 8.dp,
                animationSpec = if (reducedMotion) tween(0) else AppMotion.springControls(),
                label = "pill_sr_$index"
            )
            val endR by animateDpAsState(
                targetValue = if (selected || isLast) 23.dp else 8.dp,
                animationSpec = if (reducedMotion) tween(0) else AppMotion.springControls(),
                label = "pill_er_$index"
            )
            val bg by animateColorAsState(
                targetValue = if (selected) tokens.pri else tokens.c2,
                animationSpec = tween(if (reducedMotion) 0 else 250),
                label = "pill_bg_$index"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) tokens.onPri else tokens.on,
                animationSpec = tween(if (reducedMotion) 0 else 250),
                label = "pill_fg_$index"
            )

            Row(
                modifier = Modifier
                    .weight(weight.coerceAtLeast(0.01f))
                    .height(46.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = startR.coerceAtLeast(0.dp),
                            bottomStart = startR.coerceAtLeast(0.dp),
                            topEnd = endR.coerceAtLeast(0.dp),
                            bottomEnd = endR.coerceAtLeast(0.dp)
                        )
                    )
                    .background(bg)
                    .selectable(
                        selected = selected,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(mode) }
                    )
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = AppType.pillButton,
                    color = fg,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun MinDurationPillGroup(
    selectedSeconds: Int,
    onSelect: (Int) -> Unit
) {
    val tokens = LocalMusicTokens.current
    val reducedMotion = rememberReducedMotion()
    val options = listOf(
        0 to "Off",
        15 to "15s",
        30 to "30s",
        60 to "60s",
        120 to "2m"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEachIndexed { index, (seconds, label) ->
            val selected = seconds == selectedSeconds
            val isFirst = index == 0
            val isLast = index == options.lastIndex

            val startR by animateDpAsState(
                targetValue = if (selected || isFirst) 21.dp else 8.dp,
                animationSpec = if (reducedMotion) tween(0) else AppMotion.springControls(),
                label = "min_sr_$index"
            )
            val endR by animateDpAsState(
                targetValue = if (selected || isLast) 21.dp else 8.dp,
                animationSpec = if (reducedMotion) tween(0) else AppMotion.springControls(),
                label = "min_er_$index"
            )
            val bg by animateColorAsState(
                targetValue = if (selected) tokens.pri else tokens.c2,
                animationSpec = tween(if (reducedMotion) 0 else 250),
                label = "min_bg_$index"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) tokens.onPri else tokens.on,
                animationSpec = tween(if (reducedMotion) 0 else 250),
                label = "min_fg_$index"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = startR.coerceAtLeast(0.dp),
                            bottomStart = startR.coerceAtLeast(0.dp),
                            topEnd = endR.coerceAtLeast(0.dp),
                            bottomEnd = endR.coerceAtLeast(0.dp)
                        )
                    )
                    .background(bg)
                    .selectable(
                        selected = selected,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(seconds) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = AppType.pillButton,
                    color = fg,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun ExcludedFolderRow(
    folder: AudioFolder,
    excluded: Boolean,
    onToggle: () -> Unit
) {
    val tokens = LocalMusicTokens.current
    val countLabel = if (folder.count == 1) "1 file" else "${folder.count} files"
    val pathLabel = if (folder.path.isBlank()) "Internal storage" else folder.path

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.c2)
            .toggleable(
                value = excluded,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onValueChange = { onToggle() }
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.displayName,
                style = AppType.cardTitle,
                color = tokens.on,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$pathLabel · $countLabel",
                style = AppType.cardSub,
                color = tokens.on2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        ExpressiveSwitch(checked = excluded)
    }
}
