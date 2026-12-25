package com.expressive.keyboard

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

// ============================================================================
// 12.2.2D: Size and position, redesigned. A live diagram of your layout pinned on top, full-width drag bars instead of
// the small tiles, a sliding phone for one-handed mode and profile cards. Every setting is the same one as before.
// ============================================================================

private fun pct(v: Float) = "${(v * 100).roundToInt()}%"
private fun dpText(v: Float) = "${v.roundToInt()} dp"

private fun android.content.Context.putF(key: String, v: Float) = KeyboardPrefs.edit(this) { putFloat(key, v) }

// ------------------------------------------------------------------------------------------------ pinned hero

/** The layout as a little drawing that bounces when a setting changes. Tap the card to try typing. */
@Composable
internal fun SizeHero(settings: KeyboardSettings, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    var typing by rememberSaveable { mutableStateOf(false) }
    val bouncy = spring<Float>(dampingRatio = 0.55f, stiffness = 260f)
    val floating = settings.floating
    val one = settings.oneHanded
    val keyDp = if (floating) settings.floatKeyHeightDp else settings.keyHeightDp
    val width by animateFloatAsState(
        if (floating) settings.floatWidth * 0.8f else if (one != "OFF") settings.oneHandedWidth else settings.keyboardWidth, bouncy, label = "heroW"
    )
    val side by animateFloatAsState(if (!floating && one == "LEFT") 0f else if (!floating && one == "RIGHT") 1f else 0.5f, bouncy, label = "heroSide")
    val tall by animateFloatAsState(((keyDp - 28f) / 68f).coerceIn(0f, 1f), bouncy, label = "heroH")
    val lift by animateFloatAsState(if (floating) 1f else 0f, bouncy, label = "heroLift")
    val round by animateFloatAsState(settings.cornerRadiusDp, bouncy, label = "heroR")
    val gapDp by animateFloatAsState(settings.keySpacingDp, bouncy, label = "heroGap")
    val screen = cs.surface
    val key = cs.primaryContainer
    val tray = cs.surfaceContainerHigh
    val accent = cs.primary

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(44.dp, 30.dp, 44.dp, 30.dp)).background(cs.primary)
                .clickable(onClickLabel = uiL("Try typing", "Печатать")) { typing = !typing }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Canvas(Modifier.size(128.dp, 84.dp).clip(RoundedCornerShape(20.dp)).background(screen)) {
                val gap = gapDp.dp.toPx() * 0.4f
                val rowH = size.height * (0.08f + 0.13f * tall)
                val kw = (size.width - 8.dp.toPx()) * width
                val left = 4.dp.toPx() + (size.width - 8.dp.toPx() - kw) * side
                var y = size.height - 4 * rowH - 3 * gap - 4.dp.toPx() - lift * size.height * 0.16f
                val r = CornerRadius(round.dp.toPx() * 0.22f)
                drawRoundRect(
                    tray, Offset(left - 3.dp.toPx(), y - 3.dp.toPx()), Size(kw + 6.dp.toPx(), 4 * rowH + 3 * gap + 6.dp.toPx()),
                    CornerRadius(8.dp.toPx() + round.dp.toPx() * 0.3f)
                )
                for (count in listOf(10, 9, 7)) {
                    val cell = (kw - gap * 9) / 10
                    var x = left + (kw - cell * count - gap * (count - 1)) / 2
                    repeat(count) {
                        drawRoundRect(key, Offset(x, y), Size(cell, rowH), r)
                        x += cell + gap
                    }
                    y += rowH + gap
                }
                var x = left
                listOf(0.18f, 0.6f, 0.22f).forEachIndexed { i, part ->
                    val w = (kw - 2 * gap) * part
                    drawRoundRect(if (i == 2) accent else key, Offset(x, y), Size(w, rowH), r)
                    x += w + gap
                }
            }
            Column(Modifier.weight(1f)) {
                Text(uiL("${dpText(keyDp)} keys", "Клавиши ${dpText(keyDp)}"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = cs.onPrimary)
                Text(
                    when {
                        floating -> uiL("Floating", "Плавающая")
                        one == "LEFT" -> uiL("One hand, left", "Одной рукой, слева")
                        one == "RIGHT" -> uiL("One hand, right", "Одной рукой, справа")
                        else -> uiL("${pct(settings.keyboardWidth)} wide", "Ширина ${pct(settings.keyboardWidth)}")
                    },
                    style = MaterialTheme.typography.bodyMedium, color = cs.onPrimary
                )
                Text(uiL("Tap to try", "Нажмите, чтобы проверить"), style = MaterialTheme.typography.labelMedium, color = cs.onPrimary.copy(alpha = 0.8f))
            }
        }
        AnimatedVisibility(typing) {
            val dark = keyboardIsDark(settings)
            val plugin = PluginRepository.skinPlugin(settings)
            val base = plugin?.skin
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(glassSurface(cs.surfaceBright))) {
                if (plugin != null && base != null) {
                    val skin = remember(plugin, settings.skinOptions, settings.userAccent, settings.colorAccentText, settings.keyOpacity, dark) {
                        runCatching { ThemeOptions.build(plugin, base, ThemeOptions.values(settings, plugin.id), settings, dark) }.getOrNull()
                    }
                    SkinMiniPreview(skin, settings, Modifier.fillMaxWidth().height(170.dp).padding(12.dp), interactive = true)
                } else LiveKeyboardPreview(settings, Modifier.padding(12.dp))
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ parts

@Composable
private fun SizeHeading(text: String) {
    Text(text, Modifier.padding(start = 8.dp, top = 6.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SizeCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(glassSurface(MaterialTheme.colorScheme.surfaceBright)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content
    )
}

/** A thick slider: the whole bar is the handle. It grows while you hold it and saves when you let go. */
@Composable
private fun DragBar(label: String, value: Float, range: ClosedFloatingPointRange<Float>, format: (Float) -> String, onCommit: (Float) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var local by remember(value) { mutableStateOf(value.coerceIn(range.start, range.endInclusive)) }
    var held by remember { mutableStateOf(false) }
    val commit by rememberUpdatedState(onCommit)
    val height by animateDpAsState(if (held) 70.dp else 58.dp, spring(dampingRatio = 0.45f, stiffness = 500f), label = "barH")
    val corner by animateDpAsState(if (held) 16.dp else 29.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "barR")
    val span = range.endInclusive - range.start
    fun at(x: Float, w: Int) = (range.start + span * (x / w.coerceAtLeast(1))).coerceIn(range.start, range.endInclusive)
    val fill = cs.primaryContainer
    val handle = cs.primary
    Box(
        Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(corner)).background(cs.surfaceContainer)
            .pointerInput(range, value) { detectTapGestures { local = at(it.x, size.width); commit(local) } }
            .pointerInput(range, value) {
                detectHorizontalDragGestures(
                    onDragStart = { held = true; local = at(it.x, size.width) },
                    onDragEnd = { held = false; commit(local) },
                    onDragCancel = { held = false; commit(local) }
                ) { change, _ ->
                    change.consume()
                    local = at(change.position.x, size.width)
                }
            }
            .drawBehind {
                val x = size.width * ((local - range.start) / span)
                drawRect(fill, size = Size(x, size.height))
                val w = 6.dp.toPx()
                drawRoundRect(handle, Offset((x - w).coerceAtLeast(4.dp.toPx()), size.height * 0.2f), Size(w, size.height * 0.6f), CornerRadius(w))
            }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(local, range)
                setProgress { commit(it.coerceIn(range.start, range.endInclusive)); true }
            }
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSurface, maxLines = 2)
            Text(format(local), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = cs.onSurface)
        }
    }
}

@Composable
private fun SizePills(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (id, label) ->
            val on = id == selected
            val corner by animateDpAsState(if (on) 18.dp else 29.dp, label = "pillR")
            Box(
                Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(corner)).background(if (on) cs.primary else cs.surfaceContainer)
                    .clickable { onSelect(id) }.padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold,
                    color = if (on) cs.onPrimary else cs.onSurface, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SizeButton(label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(bg).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = fg)
    }
}

/** Real-size keys that follow height, corner, gaps, letter size and Enter width. */
@Composable
private fun KeySpecimen(settings: KeyboardSettings) {
    val cs = MaterialTheme.colorScheme
    val bouncy = spring<Dp>(dampingRatio = 0.5f, stiffness = 300f)
    val h by animateDpAsState(settings.keyHeightDp.dp, bouncy, label = "specH")
    val r by animateDpAsState(settings.cornerRadiusDp.dp, bouncy, label = "specR")
    val gap by animateDpAsState(settings.keySpacingDp.dp, bouncy, label = "specGap")
    val rowGap by animateDpAsState(settings.rowSpacingDp.dp, bouncy, label = "specRow")
    SizeCard {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(rowGap.coerceAtLeast(0.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
            listOf("qwe", "asd").forEachIndexed { row, letters ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap.coerceAtLeast(0.dp))) {
                    letters.forEach { c ->
                        Box(Modifier.size(44.dp, h).clip(RoundedCornerShape(r.coerceAtLeast(0.dp))).background(cs.surfaceContainer), contentAlignment = Alignment.Center) {
                            Text(c.toString(), fontSize = (22 * settings.keyLabelScale).sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
                        }
                    }
                    Box(
                        Modifier.size(54.dp * settings.enterWidth, h).clip(RoundedCornerShape(r.coerceAtLeast(0.dp)))
                            .background(if (row == 1) cs.primary else cs.surfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (row == 1) Icon(Icons.Rounded.KeyboardReturn, null, tint = cs.onPrimary)
                        else Icon(Icons.AutoMirrored.Rounded.Backspace, null, tint = cs.onSurface)
                    }
                }
            }
        }
    }
}

/** A phone whose keyboard slides to the side you pick. */
@Composable
private fun OneHandStage(settings: KeyboardSettings) {
    val cs = MaterialTheme.colorScheme
    val bouncy = spring<Float>(dampingRatio = 0.5f, stiffness = 220f)
    val one = settings.oneHanded
    val bias by animateFloatAsState(if (one == "LEFT") -1f else if (one == "RIGHT") 1f else 0f, bouncy, label = "oneBias")
    val width by animateFloatAsState(if (one == "OFF") 1f else settings.oneHandedWidth, bouncy, label = "oneW")
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(150.dp, 190.dp).clip(RoundedCornerShape(30.dp)).background(cs.inverseSurface).padding(5.dp)) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(25.dp)).background(cs.surface).padding(6.dp)) {
                Column(
                    Modifier.align(BiasAlignment(bias.coerceIn(-1f, 1f), 1f)).fillMaxWidth(width.coerceIn(0.4f, 1f))
                        .clip(RoundedCornerShape(16.dp)).background(cs.primaryContainer).padding(5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    repeat(3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(5) { Box(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(cs.primary)) }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ Size and Position tabs

@Composable
internal fun KeyboardSizePage(settings: KeyboardSettings) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tabs = LocalPageTabs.current
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val sizeTab = tabs == null || tabs.shows("Клавиши: размер и форма")
    val placeTab = tabs == null || tabs.shows("Режим одной руки")
    // with the new look the hero is pinned above the page (MainActivity)
    if (!LocalNewLook.current && (sizeTab || placeTab)) SizeHero(settings)

    if (sizeTab) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SizeHeading(tr("Клавиши: размер и форма"))
        KeySpecimen(settings)
        SizeCard {
            DragBar(tr("Высота клавиш"), settings.keyHeightDp, 32f..(if (tablet) 96f else 68f), ::dpText) { context.putF("key_height_dp", it) }
            DragBar(tr("Скругление клавиш"), settings.cornerRadiusDp, 6f..30f, ::dpText) { context.putF("corner_radius_dp", it) }
            DragBar(tr("Промежуток между клавишами"), settings.keySpacingDp, 2f..8f, ::dpText) { context.putF("key_spacing_dp", it) }
            DragBar(tr("Промежуток между рядами"), settings.rowSpacingDp, 2f..12f, ::dpText) { context.putF("row_spacing_dp", it) }
            DragBar(tr("Размер букв"), settings.keyLabelScale, 0.7f..1.4f, ::pct) { context.putF("key_label_scale", it) }
            DragBar(tr("Ширина клавиши ввода"), settings.enterWidth, 1f..1.8f, ::pct) { context.putF("enter_width", it) }
            if (settings.showNumberRow) DragBar(tr("Высота ряда цифр"), settings.numberRowScale, 0.6f..1.1f, ::pct) { context.putF("number_row_scale", it) }
        }

        if (settings.showEmojiKey) {
            SizeHeading(tr("Кнопка эмодзи: размер и место"))
            EmojiStripPreview(settings)
            SizeCard {
                DragBar(tr("Ширина кнопки эмодзи"), settings.emojiKeyWidth, 0.7f..2.2f, ::pct) { context.putF("emoji_key_width", it) }
                DragBar(tr("Размер значка эмодзи"), settings.emojiKeyIconScale, 0.7f..1.8f, ::pct) { context.putF("emoji_key_icon_scale", it) }
                SizePills(
                    listOf("DEFAULT" to tr("Рядом с языком"), "START" to tr("Первой в ряду"), "AFTER_SPACE" to tr("После пробела")), settings.emojiKeyPos
                ) { v -> KeyboardPrefs.edit(context) { putString("emoji_key_pos", v) } }
                SizeButton(tr("Сбросить кнопку эмодзи"), cs.primaryContainer, cs.onPrimaryContainer) {
                    KeyboardPrefs.edit(context) {
                        putFloat("emoji_key_width", 1f)
                        putFloat("emoji_key_icon_scale", 1f)
                        putString("emoji_key_pos", "DEFAULT")
                    }
                }
            }
        }

        SizeHeading(tr("Рамка и отступы клавиатуры"))
        FramePreview(settings)
        SizeCard {
            DragBar(tr("Ширина клавиатуры"), settings.keyboardWidth, 0.5f..1f, ::pct) { context.putF("keyboard_width", if (it > 0.98f) 1f else it) }
            DragBar(tr("Отступы по бокам"), settings.sidePaddingDp, 0f..32f, ::dpText) { context.putF("side_padding_dp", it) }
            DragBar(tr("Отступ снизу"), settings.bottomOffsetDp, BOTTOM_OFFSET_RANGE, ::dpText) { context.putF("bottom_offset_dp", it) }
            DragBar(tr("Размер клавиатуры в альбомной"), settings.landscapeScale, 0.7f..1.8f, ::pct) { context.putF("landscape_scale", it) }
        }

        SizeHeading(tr("Панель над клавишами"))
        BarPreview(settings.headerHeightDp, settings.topBarHeightDp)
        SizeCard {
            DragBar(tr("Толщина верхней панели"), settings.headerHeightDp, 40f..60f, ::dpText) { context.putF("header_height_dp", it) }
            DragBar(tr("Высота строки вставки"), settings.topBarHeightDp, 28f..80f, ::dpText) { context.putF("top_bar_height_dp", it) }
            DragBar(tr("Масштаб полосы (DPI)"), settings.topBarScale, 0.7f..1.5f, ::pct) { context.putF("top_bar_scale", it) }
            DragBar(tr("Отступы полосы по бокам"), settings.topBarSideDp, 0f..96f, ::dpText) { context.putF("top_bar_side_dp", it) }
            DragBar(tr("Отступ полосы сверху"), settings.topBarTopDp, 0f..16f, ::dpText) { context.putF("top_bar_top_dp", it) }
            DragBar(tr("Скругление снизу"), settings.topBarRoundBottomDp, 0f..48f, ::dpText) { context.putF("top_bar_round_bottom_dp", it) }
            DragBar(tr("Скругление сверху"), settings.topBarRoundTopDp, 0f..48f, ::dpText) { context.putF("top_bar_round_top_dp", it) }
            SizeButton(tr("Reset"), cs.primaryContainer, cs.onPrimaryContainer) {
                KeyboardPrefs.edit(context) {
                    putFloat("top_bar_height_dp", 40f)
                    putFloat("top_bar_scale", 1f)
                    putFloat("top_bar_side_dp", 0f)
                    putFloat("top_bar_top_dp", 0f)
                    putFloat("top_bar_round_bottom_dp", 28f)
                    putFloat("top_bar_round_top_dp", 0f)
                }
            }
        }
    }

    if (placeTab) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SizeHeading(tr("Режим одной руки"))
        SizeCard {
            OneHandStage(settings)
            SizePills(listOf("OFF" to tr("Выкл"), "LEFT" to tr("Слева"), "RIGHT" to tr("Справа")), settings.oneHanded) { v ->
                KeyboardPrefs.edit(context) { putString("one_handed", v) }
            }
            DragBar(tr("Ширина клавиатуры"), settings.oneHandedWidth, 0.55f..0.9f, ::pct) { context.putF("one_handed_w", it) }
        }

        SizeHeading(tr("Плавающая клавиатура"))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(44.dp, 30.dp, 44.dp, 30.dp)).background(cs.tertiaryContainer)
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(tr("Плавающая клавиатура"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = cs.onTertiaryContainer)
                Text(uiL("Drag it by the top bar", "Перетаскивайте за полоску сверху"), style = MaterialTheme.typography.bodyMedium, color = cs.onTertiaryContainer)
            }
            Switch(checked = settings.floating, onCheckedChange = { on -> KeyboardPrefs.edit(context) { putBoolean("floating_keyboard", on) } })
        }
        FloatingPreview()
        AnimatedVisibility(settings.floating) {
            SizeCard {
                DragBar(tr("Ширина плавающей клавиатуры"), settings.floatWidth, 0.5f..1f, ::pct) { context.putF("float_width", it) }
                DragBar(tr("Высота клавиш плавающей клавиатуры"), settings.floatKeyHeightDp, 28f..68f, ::dpText) { context.putF("float_key_height_dp", it) }
            }
        }

        SizeHeading(tr("Масштаб клавиатуры (DPI)"))
        DpiCard(settings.customDpi.toString(), context.resources.displayMetrics.densityDpi) { v ->
            KeyboardPrefs.edit(context) { putInt("custom_dpi", v.toIntOrNull() ?: 0) }
        }
        val system = tr("Как в системе")
        SizeCard {
            DragBar(
                tr("Своё значение DPI"), if (settings.customDpi == 0) 160f else settings.customDpi.toFloat(), 160f..640f,
                { if (it <= 165f) system else "${it.roundToInt()} dpi" }
            ) { v -> KeyboardPrefs.edit(context) { putInt("custom_dpi", if (v <= 165f) 0 else (v / 10f).roundToInt() * 10) } }
        }
    }
}

// ------------------------------------------------------------------------------------------------ Profiles tab

@Composable
internal fun LayoutProfilesPage() {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tabs = LocalPageTabs.current
    var tick by remember { mutableIntStateOf(0) }
    val names = remember(tick) { LayoutProfiles.names(context) }
    var naming by remember { mutableStateOf(false) }
    var exporting by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val name = exporting
        exporting = null
        if (uri != null && name != null) {
            val ok = runCatching {
                val text = LayoutProfiles.export(context, name) ?: error("missing")
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } ?: error("no stream")
            }.isSuccess
            Toast.makeText(context, if (ok) tr("Profile exported") else tr("Export failed"), Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val result = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { readLimited(it, 70_000) } ?: error("Could not open the file")
                LayoutProfiles.import(context, String(bytes)).getOrThrow()
            }
            result.onSuccess { Toast.makeText(context, tr("Imported: {0}", it), Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, tr("Import failed: {0}", it.message ?: ""), Toast.LENGTH_LONG).show() }
            tick++
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (tabs == null || tabs.shows("Your profiles")) {
            Text(
                tr("A profile saves your key size, gaps, margins, one-hand and floating setup, DPI and emoji key. Colours and themes are not part of it."),
                Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(cs.primaryContainer).padding(22.dp),
                style = MaterialTheme.typography.bodyMedium, color = cs.onPrimaryContainer
            )
            SizeHeading(tr("Your profiles"))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cell = (maxWidth - 10.dp) / 2
                // saved profiles, then the dashed "save" slot (null)
                val items: List<String?> = names.toList<String?>() + listOf<String?>(null)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { n ->
                                if (n == null) SaveSlot(cell) { naming = true }
                                else ProfileCard(
                                    n, cell,
                                    onApply = {
                                        val ok = LayoutProfiles.apply(context, n)
                                        Toast.makeText(context, if (ok) tr("Applied: {0}", n) else tr("This profile is empty"), Toast.LENGTH_SHORT).show()
                                    },
                                    onExport = { exporting = n; exportLauncher.launch("layout-$n.json") },
                                    onDelete = { confirmDelete = n }
                                )
                            }
                        }
                    }
                }
            }
        }
        if (tabs == null || tabs.shows("Share a profile")) {
            SizeButton(tr("Import a profile file"), cs.tertiaryContainer, cs.onTertiaryContainer) { importLauncher.launch(arrayOf("*/*")) }
        }
    }
    if (naming) NameDialog("Name this profile", { naming = false }) { name ->
        naming = false
        if (LayoutProfiles.save(context, name)) tick++ else Toast.makeText(context, tr("Could not save: empty name or too many profiles"), Toast.LENGTH_LONG).show()
    }
    confirmDelete?.let { n ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(tr("Удалить «{0}»?", n)) },
            confirmButton = { Button(onClick = { LayoutProfiles.delete(context, n); confirmDelete = null; tick++ }) { Text(tr("Удалить")) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(tr("Отмена")) } }
        )
    }
}

@Composable
private fun ProfileCard(name: String, width: Dp, onApply: () -> Unit, onExport: () -> Unit, onDelete: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.size(width, 154.dp).clip(RoundedCornerShape(30.dp)).background(glassSurface(cs.surfaceBright)).clickable(onClick = onApply)) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(18.dp)).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Straighten, null, tint = cs.onPrimaryContainer)
            }
            Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, uiL("More", "Ещё")) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(tr("Export")) }, leadingIcon = { Icon(Icons.Rounded.Share, null) }, onClick = { menu = false; onExport() })
                DropdownMenuItem(text = { Text(tr("Удалить")) }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun SaveSlot(width: Dp, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val line = cs.outline
    Column(
        Modifier.size(width, 154.dp).clip(RoundedCornerShape(30.dp))
            .drawBehind {
                drawRoundRect(line, cornerRadius = CornerRadius(30.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))))
            }
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.Add, null, Modifier.size(32.dp))
        Text(uiL("Save current", "Сохранить текущий"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}
