package com.expressive.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

// ============================================================================
// The sections of the old «Smart tools» page. Each one now lives on the page it belongs to:
// Clipboard (pasting and typing), Diagnostics -> Health (key accuracy, safe mode, contrast, changed settings),
// Themes -> App (settings look, app icon). All local, nothing is sent anywhere.
// ============================================================================

@Composable
internal fun PastingTypingSection() {
    val context = LocalContext.current
    BetaPrefs.init(context)
    // ---- typing tools
    SettingsSection("Pasting and typing") {
        BetaToggle(Icons.Rounded.Link, "Clean links when pasting", "Removes utm_*, fbclid, gclid and similar. Search words, video ids and page numbers are never touched", BetaPrefs.LINK_CLEANER, true)
        BetaToggle(Icons.Rounded.ContentPaste, "Paste as plain text", "Drops invisible characters (zero-width spaces, soft hyphens) and turns no-break spaces into spaces", BetaPrefs.PLAIN_PASTE, false)
        BetaToggle(Icons.Rounded.Calculate, "Unit converter in the suggestion strip", "Type 5 km in miles and the answer appears next to the calculator's. Works offline; money is not converted", BetaPrefs.UNIT_CONVERT, true)
        BetaToggle(Icons.Rounded.EmojiEmotions, "Emoji suggestions", "While you type a word (or right after it), the suggestion strip offers one emoji for it, like love, pizza or привет. Tap it to add the emoji after the word. Needs the suggestion strip. On by default", BetaPrefs.EMOJI_SUGGESTIONS, true)
        BetaToggle(Icons.Rounded.Lock, "One-time codes leave the clipboard", "SMS and e-mail codes are removed from the clipboard history after the time below", BetaPrefs.CODE_EXPIRY, true)
        var sec by remember { mutableFloatStateOf(BetaPrefs.codeExpirySec.toFloat()) }
        SliderItem(
            Icons.Rounded.Timer, "Remove codes after", sec, 30f..900f, { "${it.roundToInt()} s" },
            onCommit = { sec = it; BetaPrefs.setInt(context, BetaPrefs.CODE_EXPIRY_SEC, it.roundToInt()) }
        )
        BetaToggle(Icons.Rounded.Spellcheck, "Quotation marks of the language", "\" becomes « » in Russian, “ ” in English, „ “ in German. The apostrophe stays", BetaPrefs.SMART_QUOTES, false)
        BetaToggle(Icons.Rounded.Spellcheck, "Russian dash", "A hyphen between two words becomes a dash when you press space (Russian, Ukrainian, Belarusian)", BetaPrefs.RU_DASH, false)
        BetaToggle(Icons.Rounded.Translate, "Switch layout to the script in the field", "When a field already holds text in another writing system, the layout changes to the enabled language that writes it", BetaPrefs.AUTO_SCRIPT, false)
    }
}

@Composable
internal fun KeyAccuracySection() {
    val context = LocalContext.current
    BetaPrefs.init(context)
    // ---- key accuracy
    var heat by remember { mutableIntStateOf(0) }
    SettingsSection("Key accuracy", collapsible = true) {
        BetaToggle(
            Icons.Rounded.TouchApp, "Count missed keys",
            "Counts how often each key is pressed, erased at once and where the finger lands. Never the text or the order of keys; not in password fields or incognito",
            BetaPrefs.KEY_HEATMAP, false
        ) { heat++ }
        LaunchedEffect(heat) { withContext(Dispatchers.IO) { KeyAccuracyStore.ensureLoaded(context) } }
        val rows = remember(heat) { KeyAccuracyStore.data.rows(20).take(8) }
        if (rows.isEmpty()) DiagRow("Most missed keys", "not enough presses yet")
        for (r in rows) DiagRow(
            r.key.uppercase() + "  (" + r.presses + ")",
            "${(r.missRate * 100).roundToInt()}% erased · lands ${KeyAccuracy.direction(r.meanDx, r.meanDy)}"
        )
        ActionItem(Icons.Rounded.DeleteOutline, "Delete the accuracy table", null, onClick = { KeyAccuracyStore.reset(context); heat++ })
    }
}

@Composable
internal fun SafeModeSection() {
    val context = LocalContext.current
    BetaPrefs.init(context)
    var tick by remember { mutableIntStateOf(0) }
    // ---- safe mode and update health
    SettingsSection("Safe mode and updates") {
        BetaToggle(
            Icons.Rounded.Security, "Safe mode",
            "If the keyboard crashes while starting twice in a row it starts without your own plugins. The app being ended by Android (for memory, say) does not count, and your settings are never reset",
            BetaPrefs.SAFE_MODE, true
        )
        DiagRow("Safe mode now", SafeMode.describe(context))
        if (SafeMode.hasSettingsCopy(context)) {
            ActionItem(Icons.Rounded.Restore, "Put back the settings from before the reset", "A copy kept by an older version that reset your settings", onClick = {
                val ok = SafeMode.restoreSettingsCopy(context)
                Toast.makeText(context, tr(if (ok) "Settings put back" else "Could not put the settings back"), Toast.LENGTH_SHORT).show()
                tick++
            })
        }
        BetaToggle(
            Icons.Rounded.Check, "Check after an update",
            "After an update the app checks that settings, plugins and dictionaries load, and keeps a copy of the settings from before it",
            BetaPrefs.HEALTH_CHECK, true
        )
        val report = remember(tick) { UpdateHealth.lastReport(context) }
        if (report != null) DiagRow("Last check", if (UpdateHealth.problems(context) == 0) "all fine" else "${UpdateHealth.problems(context)} problem(s)")
        if (report != null) InfoCard(Icons.Rounded.Info, report)
        if (UpdateHealth.hasBeforeUpdateCopy(context) && UpdateHealth.problems(context) > 0) {
            ActionItem(Icons.Rounded.Restore, "Put back the settings from before the update", null, onClick = {
                val ok = UpdateHealth.restoreBeforeUpdate(context)
                Toast.makeText(context, tr(if (ok) "Settings put back" else "Could not put the settings back"), Toast.LENGTH_SHORT).show()
                tick++
            })
        }
    }
}

@Composable
internal fun SettingsLookSections() {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    BetaPrefs.init(context)
    val prefs = BetaPrefs.prefs(context)
    var newLook by remember { mutableStateOf(prefs.getBoolean(BetaPrefs.NEW_LOOK, true)) }
    var fade by remember { mutableStateOf(prefs.getBoolean(BetaPrefs.FADE_TOP_BAR, true)) }
    var cardMode by remember { mutableStateOf(prefs.getString(BetaPrefs.CARD_TINT, "mix") ?: "mix") }
    var custom by remember { mutableStateOf(prefs.getInt(BetaPrefs.CARD_COLOR, 0xFFFFE08A.toInt())) }
    var cardPicker by remember { mutableStateOf(false) }
    val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(glassSurface(cs.surfaceBright))

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LookHeading(uiL("Settings look", "Вид настроек"))
        Column(card.padding(vertical = 8.dp)) {
            LookToggle(uiL("New settings look", "Новый вид настроек"), uiL("Tinted cards and bouncy tiles", "Цветные карточки и живые плитки"), newLook) {
                newLook = it
                BetaPrefs.setBool(context, BetaPrefs.NEW_LOOK, it)
            }
            LookToggle(uiL("Fading top bar", "Прозрачная шапка"), uiL("Page fades under the title", "Страница тает под заголовком"), fade) {
                fade = it
                BetaPrefs.setBool(context, BetaPrefs.FADE_TOP_BAR, it)
            }
        }
        LookHeading(uiL("Section card colour", "Цвет карточек"))
        Row(card.padding(horizontal = 8.dp, vertical = 12.dp)) {
            listOf(
                Triple("mix", uiL("Mixed", "Разные"), cs.inversePrimary), Triple("primary", uiL("Accent", "Акцент"), cs.primary),
                Triple("secondary", uiL("Soft", "Мягкий"), cs.secondaryContainer), Triple("tertiary", uiL("Warm", "Тёплый"), cs.tertiaryContainer),
                Triple("neutral", uiL("Neutral", "Серый"), cs.outlineVariant), Triple("custom", uiL("Mine", "Свой"), Color(custom))
            ).forEach { (id, label, color) ->
                val on = cardMode == id
                val shape = if (on) RoundedCornerShape(14.dp) else CircleShape
                Column(
                    Modifier.weight(1f).clickable {
                        cardMode = id
                        BetaPrefs.setString(context, BetaPrefs.CARD_TINT, id)
                        if (id == "custom") cardPicker = true
                    },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.size(40.dp).clip(shape).background(color).then(if (on) Modifier.border(3.dp, cs.onSurface, shape) else Modifier))
                    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
        LookHeading(uiL("App icon", "Значок"))
        Column(card) { AppIconPicker() }
    }
    if (cardPicker) ColorPickerDialog("Section card colour", custom, allowAuto = false, onDismiss = { cardPicker = false }) { c ->
        custom = c
        BetaPrefs.setInt(context, BetaPrefs.CARD_COLOR, c)
        cardPicker = false
    }
}

@Composable
private fun LookHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun LookToggle(title: String, subtitle: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = on, onCheckedChange = onChange)
    }
}

@Composable
internal fun ThemeContrastSection(settings: KeyboardSettings) {
    val context = LocalContext.current
    // ---- theme contrast
    SettingsSection("Theme contrast", collapsible = true) {
        val palette = rememberKeyPalette(settings)
        val keyBg = ContrastGuard.over(palette.letter.toArgb(), palette.letter.alpha, palette.background.toArgb())
        val letters = ContrastGuard.ratio(palette.onLetter.toArgb(), keyBg)
        val funcBg = ContrastGuard.over(palette.func.toArgb(), palette.func.alpha, palette.background.toArgb())
        val funcs = ContrastGuard.ratio(palette.onFunc.toArgb(), funcBg)
        fun label(r: Double) = f1(r) + ":1 " + when (ContrastGuard.grade(r)) {
            ContrastGuard.Grade.GOOD -> "good"
            ContrastGuard.Grade.OK -> "readable"
            ContrastGuard.Grade.LOW -> "hard to read"
        }
        DiagRow("Letters on keys", label(letters))
        DiagRow("Text on function keys", label(funcs))
        val photo by produceState<Int?>(null, settings.bgImageVersion) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(context.filesDir, KeyboardPrefs.BG_IMAGE_FILENAME)
                    if (!f.exists()) null else {
                        val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 16 }
                        android.graphics.BitmapFactory.decodeFile(f.absolutePath, o)?.let { bmp ->
                            val small = android.graphics.Bitmap.createScaledBitmap(bmp, 16, 16, true)
                            val px = IntArray(256)
                            small.getPixels(px, 0, 16, 0, 0, 16, 16)
                            ContrastGuard.average(px)
                        }
                    }
                }.getOrNull()
            }
        }
        photo?.let { avg ->
            val best = ContrastGuard.bestLabel(avg)
            DiagRow("Background picture", "best letters: " + if (best == ContrastGuard.DARK_LABEL) "dark" else "light")
            if (ContrastGuard.grade(ContrastGuard.ratio(palette.onLetter.toArgb(), avg)) == ContrastGuard.Grade.LOW) {
                ActionItem(Icons.Rounded.Palette, "Use ${if (best == ContrastGuard.DARK_LABEL) "dark" else "light"} letters", "The letters are hard to read on this picture", onClick = {
                    KeyboardPrefs.edit(context) { putInt("color_key_text", best) }
                })
            }
        }
    }
}

@Composable
internal fun ChangedSettingsSection() {
    val context = LocalContext.current
    // ---- changed settings
    var changedTick by remember { mutableIntStateOf(0) }
    SettingsSection("Changed settings", collapsible = true) {
        val changed = remember(changedTick) {
            runCatching {
                SettingsDiff.changed(KeyboardPrefs.prefs(context).all, KeyboardPrefs.defaultValues(), setOf("float_key_height_dp"))
            }.getOrDefault(emptyList())
        }
        if (changed.isEmpty()) DiagRow("Different from default", "nothing")
        else {
            DiagRow("Different from default", "${changed.size}")
            for (c in changed.take(60)) {
                ActionItem(
                    Icons.Rounded.Restore, c.label,
                    if (c.secret) "set (hidden). Tap to remove" else "${c.value}, default ${c.default}. Tap to reset",
                    onClick = { KeyboardPrefs.edit(context) { remove(c.key) }; changedTick++ }
                )
            }
            if (changed.size > 60) InfoCard(Icons.Rounded.Info, "The first 60 are shown.")
        }
    }
}
