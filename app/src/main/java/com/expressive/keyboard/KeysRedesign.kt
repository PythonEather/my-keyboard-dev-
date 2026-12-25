package com.expressive.keyboard

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// ============================================================================
// Keys and font, redesigned. The settings are the same ones as before, only the layout changed: the keys page has five
// clear groups (switch tiles for on/off, big pills for choices, drag bars for sizes), a live drawing of the row next to
// the space bar, and the font page starts with a big sample line.
// ============================================================================

private fun krPct(v: Float) = "${(v * 100).roundToInt()}%"

private fun krWeightName(v: Float): String = when (v.roundToInt() / 100 * 100) {
    300 -> tr("Тонкий")
    400 -> tr("Обычный")
    500 -> tr("Средний")
    600 -> tr("Полужирный")
    700 -> tr("Жирный")
    800 -> tr("Очень жирный")
    else -> tr("Чёрный")
}

private fun android.content.Context.krPutF(key: String, v: Float) = KeyboardPrefs.edit(this) { putFloat(key, v) }

private class KrToggle(
    val icon: ImageVector,
    val title: String,
    val checked: Boolean,
    val onChange: (Boolean) -> Unit,
    val subtitle: String? = null
)

// ------------------------------------------------------------------------------------------------ parts

@Composable
private fun KrHeading(text: String) {
    Text(text, Modifier.padding(start = 8.dp, top = 6.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun KrCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(glassSurface(MaterialTheme.colorScheme.surfaceBright)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content
    )
}

@Composable
private fun KrNote(text: String) {
    Text(text, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A small title (and an optional line under it) above a choice. */
@Composable
private fun KrField(title: String, caption: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
            Text(tr(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSurface)
            if (caption != null) Text(tr(caption), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        content()
    }
}

/** A thick slider: the whole bar is the handle. It grows while you hold it and saves when you let go. */
@Composable
private fun KrBar(label: String, value: Float, range: ClosedFloatingPointRange<Float>, format: (Float) -> String, onCommit: (Float) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var local by remember(value) { mutableStateOf(value.coerceIn(range.start, range.endInclusive)) }
    var held by remember { mutableStateOf(false) }
    val commit by rememberUpdatedState(onCommit)
    val barHeight by animateDpAsState(if (held) 70.dp else 58.dp, spring(dampingRatio = 0.45f, stiffness = 500f), label = "krBarH")
    val corner by animateDpAsState(if (held) 16.dp else 29.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "krBarR")
    val span = range.endInclusive - range.start
    fun at(x: Float, w: Int) = (range.start + span * (x / w.coerceAtLeast(1))).coerceIn(range.start, range.endInclusive)
    val fill = cs.primaryContainer
    val handle = cs.primary
    Box(
        Modifier.fillMaxWidth().height(barHeight).clip(RoundedCornerShape(corner)).background(cs.surfaceContainer)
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

/** Big pills, [perRow] in a row. The picked one is filled and gets a squarer corner. */
@Composable
private fun KrPills(
    options: List<Pair<String, String>>, selected: String, perRow: Int = options.size.coerceIn(1, 3),
    pillHeight: Dp = 52.dp, onSelect: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(perRow).forEach { rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowItems.forEach { (id, label) ->
                    val on = id == selected
                    val corner by animateDpAsState(if (on) 16.dp else pillHeight / 2, label = "krPillR")
                    Box(
                        Modifier.weight(1f).height(pillHeight).clip(RoundedCornerShape(corner)).background(if (on) cs.primary else cs.surfaceContainer)
                            .clickable { onSelect(id) }.padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            tr(label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold,
                            color = if (on) cs.onPrimary else cs.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                        )
                    }
                }
                repeat(perRow - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Two switch tiles in a row. A tile that is on is filled; tap anywhere on it. */
@Composable
private fun KrTiles(items: List<KrToggle>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { KrTile(it, Modifier.weight(1f).fillMaxHeight()) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun KrTile(item: KrToggle, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val corner by animateDpAsState(if (item.checked) 20.dp else 28.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "krTileR")
    val ink = if (item.checked) cs.onPrimaryContainer else cs.onSurface
    Column(
        modifier.clip(RoundedCornerShape(corner)).background(if (item.checked) cs.primaryContainer else cs.surfaceContainer)
            .toggleable(value = item.checked, role = Role.Switch, onValueChange = item.onChange).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(item.icon, null, Modifier.size(26.dp), tint = if (item.checked) cs.onPrimaryContainer else cs.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Switch(checked = item.checked, onCheckedChange = null)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tr(item.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ink, maxLines = 3)
            if (item.subtitle != null) {
                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.75f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A full-width switch row for the switches that need a long explanation. */
@Composable
private fun KrSwitchRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainer)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, Modifier.size(26.dp), tint = cs.primary)
        Column(Modifier.weight(1f)) {
            Text(tr(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSurface)
            Text(tr(subtitle), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** A tappable row that opens something: another page, or the file picker. */
@Composable
private fun KrNavRow(icon: ImageVector, title: String, subtitle: String?, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(cs.primaryContainer).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, null, Modifier.size(26.dp), tint = cs.onPrimaryContainer)
        Column(Modifier.weight(1f)) {
            Text(tr(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = cs.onPrimaryContainer)
            if (subtitle != null) Text(tr(subtitle), style = MaterialTheme.typography.bodySmall, color = cs.onPrimaryContainer.copy(alpha = 0.8f))
        }
        if (trailing != null) trailing()
    }
}

// ------------------------------------------------------------------------------------------------ the row next to the space bar

@Composable
private fun RowScope.KrKey(label: String, w: Float, accent: Boolean = false, icon: ImageVector? = null) {
    val cs = MaterialTheme.colorScheme
    val ink = if (accent) cs.onPrimary else cs.onSurface
    Box(
        Modifier.weight(w).height(44.dp).clip(RoundedCornerShape(14.dp)).background(if (accent) cs.primary else cs.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = ink)
        else Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The bottom row of the letters page as a drawing that follows the switches below it. */
@Composable
private fun KrSpaceRow(settings: KeyboardSettings) {
    val cs = MaterialTheme.colorScheme
    val left = settings.spaceLeftKey
    val right = settings.spaceRightKey
    val emoji = settings.showEmojiKey
    val pos = settings.emojiKeyPos
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(glassSurface(cs.surfaceBright)).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (emoji && pos == "START") KrKey("", 1f, icon = Icons.Rounded.EmojiEmotions)
        KrKey("?123", 1.4f)
        if (settings.showGlobeKey) KrKey("", 1f, icon = Icons.Rounded.Language)
        if (emoji && pos != "START" && pos != "AFTER_SPACE") KrKey("", 1f, icon = Icons.Rounded.EmojiEmotions)
        if (left.isNotEmpty()) KrKey(left, 0.8f)
        KrKey(uiL("space", "пробел"), 4f)
        if (right.isNotEmpty()) KrKey(right, 0.8f)
        if (emoji && pos == "AFTER_SPACE") KrKey("", 1f, icon = Icons.Rounded.EmojiEmotions)
        KrKey("", 1.4f, accent = true, icon = Icons.Rounded.KeyboardReturn)
    }
}

/** The key left or right of the space bar: nothing, a comma, a period, or anything up to four characters. */
@Composable
private fun KrSlot(title: String, value: String, prefKey: String, caption: String) {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf(false) }
    val selected = when (value) {
        "", ",", "." -> value
        else -> "custom"
    }
    KrField(title, if (selected == "custom") tr("Своя: «{0}»", value) else caption) {
        KrPills(listOf("" to "Нет", "," to ",", "." to ".", "custom" to "Своя…"), selected, perRow = 4, pillHeight = 48.dp) { v ->
            if (v == "custom") dialog = true else KeyboardPrefs.edit(context) { putString(prefKey, v) }
        }
    }
    if (dialog) {
        TextInputDialog(title, if (selected == "custom") value else "", "Символ, буква или эмодзи — до 4 знаков", onDismiss = { dialog = false }) { v ->
            KeyboardPrefs.edit(context) { putString(prefKey, v.trim().take(4)) }
            dialog = false
        }
    }
}

// ------------------------------------------------------------------------------------------------ the page

@Composable
internal fun KeysRedesignPage(settings: KeyboardSettings, onNavigate: (SettingsPage) -> Unit) {
    val tabs = LocalPageTabs.current
    if (tabs == null || tabs.shows("Клавиши и кнопки")) KrKeysTab(settings, onNavigate)
    if (tabs == null || tabs.shows("Шрифт")) KrFontTab(settings)
}

@Composable
private fun KrKeysTab(settings: KeyboardSettings, onNavigate: (SettingsPage) -> Unit) {
    val context = LocalContext.current
    fun flip(key: String): (Boolean) -> Unit = { v -> KeyboardPrefs.edit(context) { putBoolean(key, v) } }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. the letter keys themselves
        KrHeading(uiL("Letter keys", "Клавиши с буквами"))
        KrCard {
            KrTiles(
                listOf(
                    KrToggle(Icons.Rounded.Dialpad, "Ряд цифр", settings.showNumberRow, flip("show_number_row")),
                    KrToggle(Icons.AutoMirrored.Rounded.Label, "Подсказки на клавишах", settings.showHints, flip("show_hints"), uiL("Symbol shown on hold", "Символ при удержании")),
                    KrToggle(Icons.Rounded.TouchApp, "Всплывающая буква при нажатии", settings.keyPreview, flip("key_preview")),
                    KrToggle(Icons.Rounded.BorderOuter, "Контур клавиш", settings.showKeyBorders, flip("show_key_borders"))
                )
            )
            if (settings.showNumberRow) {
                KrBar(tr("Высота ряда цифр"), settings.numberRowScale, 0.6f..1.1f, ::krPct) { context.krPutF("number_row_scale", it) }
            }
            KrBar(tr("Ширина клавиши ввода"), settings.enterWidth, 1f..1.8f, ::krPct) { context.krPutF("enter_width", it) }
        }

        // 2. what happens when a letter is held
        KrHeading(uiL("Hold a letter", "Удержание буквы"))
        KrCard {
            KrField(
                "Удержание буквы",
                if (settings.holdMode == "SYMBOLS") "Символ, который стоит на том же месте на странице «?123», — как в Gboard"
                else "Варианты буквы (ё, ъ, буквы с ударением) и символы"
            ) {
                KrPills(listOf("VARIANTS" to "Варианты", "SYMBOLS" to "Как в Gboard"), settings.holdMode) { v ->
                    KeyboardPrefs.edit(context) { putString("hold_mode", v) }
                }
            }
            KrField("Вид окна удержания", "Как выглядят символы, которые всплывают при удержании клавиши") {
                KrPills(
                    listOf("SHAPE" to "Фигуры", "CIRCLE" to "Круги", "BOX" to "Квадраты", "PANEL" to "Одна панель"), settings.popupStyle, perRow = 2
                ) { v -> KeyboardPrefs.edit(context) { putString("popup_style", v) } }
            }
            KrNavRow(Icons.Rounded.TouchApp, "Символы при удержании", "Свои символы на любой клавише: ғ на «г», $ на «d»") {
                onNavigate(SettingsPage.LONG_PRESS)
            }
        }

        // 3. the row with the space bar
        KrHeading(uiL("Next to the space bar", "У пробела"))
        KrSpaceRow(settings)
        KrCard {
            KrTiles(
                listOf(
                    KrToggle(Icons.Rounded.EmojiEmotions, "Кнопка эмодзи", settings.showEmojiKey, flip("show_emoji_key")),
                    KrToggle(Icons.Rounded.Language, "Кнопка смены языка", settings.showGlobeKey, flip("show_globe_key")),
                    KrToggle(Icons.Rounded.MoreHoriz, "Запятая и точка на странице ?123", settings.punctuationKeys, flip("punctuation_keys"))
                )
            )
            if (settings.punctuationKeys) KrNote(tr("По бокам пробела. Удержание — другие знаки: ; : ' \" ? ! …"))
            if (settings.showGlobeKey) {
                val globeActions = listOf(
                    "LANGUAGES" to "Список языков", "SYSTEM" to "Выбор клавиатуры", "EMOJI" to "Эмодзи", "CLIPBOARD" to "Буфер обмена",
                    "VOICE" to "Голосовой ввод", "SETTINGS" to "Настройки", "ONE_HANDED" to "Режим одной руки", "OFF" to "Ничего"
                )
                KrField("Удержание кнопки языка") {
                    KrPills(globeActions, settings.globeLongPress, perRow = 2, pillHeight = 46.dp) { v ->
                        KeyboardPrefs.edit(context) { putString("globe_long_press", v) }
                    }
                }
            }
            KrSlot("Клавиша слева от пробела", settings.spaceLeftKey, "space_left_key", "Например, запятая. Удержание «,» — ; : ' \" и другие знаки")
            KrSlot("Клавиша справа от пробела", settings.spaceRightKey, "space_right_key", "Например, точка. Удержание «.» — ? ! … и другие знаки")
        }

        // 4. the bar above the keys
        KrHeading(uiL("Bar above the keys", "Панель над клавишами"))
        KrCard {
            val barTiles = buildList {
                add(KrToggle(Icons.Rounded.VerticalAlignTop, "Верхняя панель", settings.showHeader, flip("show_header"), uiL("Off: shorter keyboard", "Выкл: клавиатура ниже")))
                add(KrToggle(Icons.Rounded.Lightbulb, "Строка подсказок", settings.showSuggestions, flip("show_suggestions"), uiL("Off: tools stay on top", "Выкл: наверху инструменты")))
                add(KrToggle(Icons.Rounded.WidthFull, "Подсказкам вся ширина", settings.suggestionsFullWidth, flip("suggestions_full_width"), uiL("Hides menu and mic", "Прячет меню и микрофон")))
                add(KrToggle(Icons.Rounded.SelectAll, "Панель редактирования", settings.editBar, flip("edit_bar"), uiL("Cursor, select, copy", "Курсор, выделение, копия")))
                add(KrToggle(Icons.Outlined.Mic, "Кнопка микрофона", settings.showMicButton, flip("show_mic_button")))
            }
            KrTiles(barTiles)
            if (settings.showMicButton) {
                KrField("Кнопка справа вверху", "Что делает кнопка микрофона. Удержание — голосовой ввод") {
                    KrPills(
                        listOf(
                            "VOICE" to "Микрофон", "EMOJI" to "Эмодзи", "CLIPBOARD" to "Буфер", "TRANSLATE" to "Перевод",
                            "GIF" to "GIF", "UNDO" to "Отменить", "HIDE" to "Скрыть", "LANG" to "Смена языка", "STYLE" to "Text styles"
                        ),
                        settings.micAction, perRow = 3, pillHeight = 46.dp
                    ) { v -> KeyboardPrefs.edit(context) { putString("mic_action", v) } }
                }
            }
            KrField("Удержание кнопки панели функций", "Короткое нажатие открывает и закрывает панель инструментов") {
                KrPills(listOf("PIN" to "Закрепить панель", "EDIT_BAR" to "Панель редактирования"), settings.toolsLongPress, perRow = 2) { v ->
                    KeyboardPrefs.edit(context) {
                        putString("tools_long_press", v)
                        // choosing the editing bar frees the button from the pinned row of tools
                        if (v == "EDIT_BAR") putBoolean("pinned_tools", false)
                    }
                }
            }
        }

        // 5. the rest
        KrHeading(uiL("More", "Ещё"))
        KrCard {
            KrSwitchRow(
                Icons.Rounded.Dialpad, "Цифровая клавиатура для чисел",
                "В полях ввода числа и номера телефона — крупные цифры 4×4, как у системной клавиатуры", settings.numberPad, flip("number_pad")
            )
            KrSwitchRow(
                Icons.Rounded.ScreenRotation, "Раздельная клавиатура в альбомной",
                "Повернули телефон — клавиатура делится на две половины по краям, до всех букв легко дотянуться", settings.landscapeSplit, flip("landscape_split")
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------ font tab

/** The letters as they look now, set in the chosen typeface, weight and size. */
@Composable
private fun KrSample(settings: KeyboardSettings) {
    val cs = MaterialTheme.colorScheme
    val font = LocalKeyFont.current
    val weight = LocalKeyWeight.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(44.dp, 30.dp, 44.dp, 30.dp)).background(cs.primary).padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("Aa", fontFamily = font, fontWeight = weight, fontSize = (46f * settings.keyLabelScale).sp, color = cs.onPrimary)
        Column(Modifier.weight(1f)) {
            Text("Qwerty 123", fontFamily = font, fontWeight = weight, fontSize = (22f * settings.keyLabelScale).sp, color = cs.onPrimary, maxLines = 1)
            Text(krWeightName(settings.fontWeight.toFloat()) + " · " + krPct(settings.keyLabelScale), style = MaterialTheme.typography.bodyMedium, color = cs.onPrimary)
        }
    }
}

@Composable
private fun KrFontTab(settings: KeyboardSettings) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val fontLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val name = withContext(Dispatchers.IO) { importCustomFont(context, uri) }
            if (name != null) {
                KeyboardPrefs.saveCustomFont(context, name)
                Toast.makeText(context, tr("Шрифт «{0}» применён", name), Toast.LENGTH_SHORT).show()
            } else Toast.makeText(context, tr("Нужен корректный файл .ttf или .otf"), Toast.LENGTH_LONG).show()
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        KrHeading(tr("Шрифт"))
        KrSample(settings)
        if (settings.skinPlugin.isNotEmpty()) {
            KrNote(tr("У темы может быть свой шрифт — выбрать, какой важнее, можно в «Темы» → «Шрифт в этой теме»."))
        }
        KrCard {
            KrField("Начертание", if (settings.fontStyle == "CUSTOM") tr("Свой шрифт: {0}", settings.customFontName) else null) {
                KrPills(
                    listOf("ROUNDED" to "Округлый", "SYSTEM" to "Системный", "SERIF" to "Serif", "MONOSPACE" to "Mono", "PIXEL" to "Пиксели"),
                    settings.fontStyle, perRow = 3, pillHeight = 48.dp
                ) { f -> KeyboardPrefs.edit(context) { putString("font_style", f) } }
            }
            KrBar(tr("Толщина букв"), settings.fontWeight.toFloat(), 300f..900f, ::krWeightName) { v ->
                KeyboardPrefs.edit(context) { putInt("font_weight", (v / 100f).roundToInt() * 100) }
            }
            KrBar(tr("Размер букв"), settings.keyLabelScale, 0.7f..1.4f, ::krPct) { context.krPutF("key_label_scale", it) }
            KrNavRow(
                Icons.Rounded.FontDownload, "Загрузить свой шрифт", "Файл .ttf или .otf",
                trailing = if (settings.customFontName.isNotEmpty()) {
                    {
                        IconButton(onClick = { KeyboardPrefs.resetCustomFont(context) }) {
                            Icon(Icons.Rounded.DeleteOutline, tr("Удалить шрифт"), tint = cs.error)
                        }
                    }
                } else null
            ) { fontLauncher.launch("*/*") }
        }

        // the wavy shape of the buttons: menu and microphone buttons, the hint above a pressed key
        KrHeading(tr("Форма кнопок"))
        KrCard {
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) { ShapePicker(settings) }
            // ready-made shapes (heart, diamond, arrow...) and the circle have no waves
            val tunable = ExpressiveShapePreset.fromId(settings.shapePreset).tunable
            if (tunable) {
                KrBar(tr("Количество волн"), settings.waveCount.toFloat(), 4f..18f, { "${it.roundToInt()}" }) { v ->
                    KeyboardPrefs.edit(context) { putInt("wave_count", v.roundToInt()) }
                }
                KrBar(tr("Глубина волн"), settings.waveAmplitudePercent, 0f..14f, { "${it.roundToInt()}%" }) { v ->
                    KeyboardPrefs.edit(context) { putFloat("wave_amplitude_percent", v) }
                }
            }
        }

        // the bubble that shows a letter while a key is pressed can have its own shape
        KrHeading(uiL("Letter popup shape", "Форма всплывающей буквы"))
        KrCard {
            KrField(
                "Letter popup shape",
                "The bubble above a pressed key. It only takes a shape when Shapes is set to Many (Colors and background)"
            ) {
                KrPills(
                    listOf("SAME" to "Same as the buttons", "OWN" to "Its own shape"),
                    if (settings.popupShapePreset.isEmpty()) "SAME" else "OWN", perRow = 2
                ) { v -> KeyboardPrefs.edit(context) { putString("popup_shape_preset", if (v == "SAME") "" else settings.shapePreset) } }
            }
            if (settings.popupShapePreset.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) { PopupShapePicker(settings) }
        }
    }
}
