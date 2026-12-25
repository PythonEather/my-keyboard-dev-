@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.ui.text.ExperimentalTextApi::class
)

package com.expressive.keyboard

import android.Manifest
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface as AndroidTypeface
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.OpenableColumns
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.Window
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState

// ============================================================================
// 12.1.0 beta 92: the Themes page, rebuilt from the concept.
//   Pinned strip "Now wearing" (a small keyboard, the theme name, colour dots, a round Try typing button)
//   Themes tab: filter chips, a swipeable hero carousel, brightness, accent colours, liquid glass
//   Custom tab: edit card, From scratch / Import, a shelf of saved themes, Save, three steps
//   Auto tab:   one card for day and night, one card for the theme of each app
// All settings, saved looks and rules are the same ones as before; only the screens are new.
// ============================================================================

private class TrTheme(val title: String, val subtitle: String, val skinId: String, val group: Int)

private class TrMenuItem(val label: String, val icon: ImageVector, val onClick: () -> Unit)

private val TrAccentChoices: List<Int> =
    listOf(0xFFF76B15, 0xFF30A46C, 0xFF0090FF, 0xFF8E4EC6, 0xFFE2B714, 0xFF1C1B1F).map { it.toInt() }

private val TrBlobColors: List<Color> =
    listOf(Color(0xFFBDD3A0), Color(0xFFEBA98A), Color(0xFFDDBD8B), Color(0xFFCFC4EE), Color(0xFFA9D3D8))

/** 1 Material, 2 Brands, 3 Glass; 4 is "More" (themes from plugins and your own). */
private fun trGroup(d: DesignStyle): Int = when (d) {
    DesignStyle.EXPRESSIVE, DesignStyle.MATERIAL, DesignStyle.CLASSIC -> 1
    DesignStyle.SAMSUNG, DesignStyle.NOTHING, DesignStyle.MINECRAFT -> 2
    DesignStyle.GLASS, DesignStyle.NEON, DesignStyle.NEUMORPH -> 3
    else -> 4
}

// ------------------------------------------------------------------------------------------------ small parts

@Composable
private fun Modifier.trCard(color: Color = MaterialTheme.colorScheme.surfaceBright, radius: Dp = 28.dp): Modifier =
    this.clip(RoundedCornerShape(radius)).background(glassSurface(color))

/** Lets a horizontal shelf run out to the screen edges (the page keeps 16 dp on each side). */
private fun Modifier.trBleed(): Modifier = this.layout { measurable, constraints ->
    val bleed = 16.dp.roundToPx()
    val w = constraints.maxWidth + bleed * 2
    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed, 0) }
}

@Composable
private fun TrLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.2.sp, maxLines = 1
    )
}

/** A row of choices in one rounded track; the open one is a filled pill. */
@Composable
private fun TrSegments(
    options: List<Pair<String, String>>, selected: String, modifier: Modifier = Modifier,
    track: Color = MaterialTheme.colorScheme.surfaceBright, onSelect: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().trCard(track, 30.dp).padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (id, label) ->
            val on = id == selected
            val bg by animateColorAsState(if (on) cs.primaryContainer else Color.Transparent, label = "trSegBg")
            val fg by animateColorAsState(if (on) cs.onPrimaryContainer else cs.onSurfaceVariant, label = "trSegFg")
            Box(
                Modifier.weight(1f).height(44.dp).clip(CircleShape).background(bg).clickable { onSelect(id) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TrChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) cs.primary else glassSurface(cs.surfaceBright), label = "trChipBg")
    val fg by animateColorAsState(if (selected) cs.onPrimary else cs.onSurface, label = "trChipFg")
    Box(Modifier.clip(CircleShape).background(bg).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 11.dp)) {
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
private fun TrDot(color: Color, outline: Boolean = false) {
    Box(
        Modifier.size(14.dp).clip(CircleShape).background(color)
            .then(if (outline) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape) else Modifier)
    )
}

/** A small picture of the keyboard in a saved look. A name that is empty or "my normal theme" shows the theme you wear now. */
@Composable
internal fun LookThumb(name: String?, settings: KeyboardSettings, modifier: Modifier) {
    val context = LocalContext.current
    val shown = remember(name, settings) {
        if (name.isNullOrEmpty() || name == AutoLookRules.BASE) settings
        else LookStore.values(context, name)?.let { v -> runCatching { KeyboardPrefs.settingsWith(context, v) }.getOrNull() } ?: settings
    }
    BakedSkinPreview(shown.skinPlugin, PluginRepository.skinPlugin(shown), shown, keyboardIsDark(shown), modifier)
}

@Composable
private fun TrHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
}

/** Equal pills in one row; the chosen one is filled with the accent. */
@Composable
private fun TrPills(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (id, label) ->
            val on = id == selected
            val bg by animateColorAsState(if (on) cs.primary else glassSurface(cs.surfaceBright), label = "trPillBg")
            val corner by animateDpAsState(if (on) 18.dp else 24.dp, label = "trPillCorner")
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(corner)).background(bg).clickable { onSelect(id) },
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold,
                    color = if (on) cs.onPrimary else cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ pinned strip

/** Pinned under the tabs of the Themes page: what the keyboard wears now. The round button opens a box to type in. */
@Composable
internal fun NowWearingStrip(settings: KeyboardSettings, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val dark = keyboardIsDark(settings)
    val plugin = PluginRepository.skinPlugin(settings)
    var typing by rememberSaveable { mutableStateOf(false) }
    val design = DesignStyle.entries.firstOrNull { it.skin == settings.skinPlugin }
    val name = when {
        design != null -> tr(design.title)
        plugin != null -> tr(plugin.name)
        else -> tr(DesignStyle.fromId(settings.designStyle).title)
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(44.dp, 30.dp, 44.dp, 30.dp)).background(cs.primary)
                .clickable(onClickLabel = uiL("Try typing", "Печатать")) { typing = !typing }.padding(horizontal = 12.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BakedSkinPreview(settings.skinPlugin, plugin, settings, dark, Modifier.size(width = 128.dp, height = 58.dp))
            Column(Modifier.weight(1f)) {
                Text(uiL("Now wearing", "Выбрана сейчас"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.onPrimary)
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = cs.onPrimary, maxLines = 2)
            }
        }
        AnimatedVisibility(visible = typing) {
            Box(Modifier.fillMaxWidth().trCard()) {
                val base = plugin?.skin
                if (plugin != null && base != null) {
                    val skin = remember(plugin, settings.skinOptions, settings.userAccent, settings.colorAccentText, settings.keyOpacity, dark) {
                        runCatching { ThemeOptions.build(plugin, base, ThemeOptions.values(settings, plugin.id), settings, dark) }.getOrNull()
                    }
                    SkinMiniPreview(skin, settings, Modifier.fillMaxWidth().height(170.dp).padding(12.dp), interactive = true)
                } else {
                    LiveKeyboardPreview(settings, Modifier.padding(12.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ Themes tab

@Composable
private fun TrThemeCard(
    t: TrTheme, selected: Boolean, plugin: KeyboardPlugin?, settings: KeyboardSettings, dark: Boolean, width: Dp, onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val corner by animateDpAsState(if (selected) 32.dp else 28.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "trCardCorner")
    val shape = RoundedCornerShape(corner)
    Column(
        Modifier.width(width).clip(shape).background(if (selected) cs.primaryContainer else glassSurface(cs.surfaceBright))
            .then(if (selected) Modifier.border(3.dp, cs.primary, shape) else Modifier)
            .clickable(onClick = onClick).padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        BakedSkinPreview(t.skinId, plugin, settings, dark, Modifier.fillMaxWidth().height(84.dp))
        Text(
            t.title, Modifier.padding(start = 4.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold, color = if (selected) cs.onPrimaryContainer else cs.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ThemesGalleryTab(settings: KeyboardSettings, onNavigate: (SettingsPage) -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val dark = keyboardIsDark(settings)
    val plugins = PluginRepository.plugins
    val designSkins = DesignStyle.entries.map { it.skin }.toSet()
    val extra = plugins.filter { it.skin != null && it.id !in designSkins }
    var filter by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(extra.isEmpty()) { if (extra.isEmpty() && filter == 4) filter = 0 }
    val all = DesignStyle.entries.map { TrTheme(tr(it.title), tr(it.subtitle), it.skin, trGroup(it)) } +
        extra.map { TrTheme(tr(it.name), if (it.builtIn) "" else uiL("Your theme", "Своя тема"), it.id, 4) }
    val shown = if (filter == 0) all else all.filter { it.group == filter }
    val current = PluginRepository.skinPlugin(settings)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TrPills(
            listOf("0" to uiL("All", "Все"), "1" to "Material", "2" to uiL("Brands", "Бренды"), "3" to uiL("Glass", "Стекло")) +
                if (extra.isNotEmpty()) listOf("4" to uiL("More", "Ещё")) else emptyList(),
            filter.toString()
        ) { filter = it.toInt() }

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell = (maxWidth - 10.dp) / 2
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                shown.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { t ->
                            val plugin = plugins.firstOrNull { it.id == t.skinId }
                            TrThemeCard(t, settings.skinPlugin == t.skinId, plugin, settings, dark, cell) {
                                val d = DesignStyle.entries.firstOrNull { it.skin == t.skinId }
                                if (d != null) d.apply(context) else ThemeEditor.apply(context, t.skinId)
                            }
                        }
                    }
                }
            }
        }

        TrHeading(uiL("Brightness", "Яркость"))
        TrPills(
            listOf("SYSTEM" to uiL("Auto", "Авто"), "LIGHT" to uiL("Light", "Светлая"), "DARK" to uiL("Dark", "Тёмная"), "AMOLED" to "AMOLED"),
            settings.themeMode
        ) { m -> KeyboardPrefs.edit(context) { putString("theme_mode", m) } }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TrAccentChoices.forEach { c ->
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color(c))
                        .then(if (settings.colorAccent == c) Modifier.border(3.dp, cs.onSurface, CircleShape) else Modifier)
                        .clickable { KeyboardPrefs.edit(context) { putInt("color_accent", c) } }
                )
            }
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(15.dp)).background(cs.primary).clickable { onNavigate(SettingsPage.COLORS) },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Add, uiL("More colors", "Другие цвета"), tint = cs.onPrimary) }
        }

        Column(Modifier.fillMaxWidth().trCard().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(cs.secondaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.BlurOn, null, tint = cs.onSecondaryContainer)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(uiL("Liquid Glass", "Жидкое стекло"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    val hint = when {
                        !settings.canUseLiquidGlass -> uiL("Needs a background picture", "Нужна картинка на фоне")
                        !settings.staticGlassOnly -> uiL("Glass lenses on any theme", "Стеклянные линзы на любой теме")
                        else -> uiL("Static glass on any theme", "Статичное стекло на любой теме")
                    }
                    Box(Modifier.clip(CircleShape).background(cs.secondaryContainer.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 5.dp)) {
                        Text(hint, style = MaterialTheme.typography.labelMedium, color = cs.onSecondaryContainer, maxLines = 2)
                    }
                }
                Switch(checked = settings.liquidGlass, onCheckedChange = { KeyboardPrefs.edit(context) { putBoolean("liquid_glass", it) } })
            }
            if (!settings.staticGlassOnly) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f).padding(start = 66.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(uiL("Merge keys", "Слияние клавиш"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            uiL("A pressed glass key melts into its neighbours", "Нажатая стеклянная клавиша сливается с соседними"),
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                        )
                    }
                    Switch(checked = settings.glassMerge, onCheckedChange = { KeyboardPrefs.edit(context) { putBoolean("glass_merge", it) } })
                }
            }
        }

        // the options of the theme you wear (its own sliders and the ones every theme has)
        if (current?.skin != null) ThemeOptionsSections(current, settings, dark)
    }
}

// ------------------------------------------------------------------------------------------------ Custom tab

@Composable
private fun TrTile(icon: ImageVector, label: String, blob: Color, onBlob: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.trCard().clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(blob), contentAlignment = Alignment.Center) { Icon(icon, null, tint = onBlob) }
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 2)
    }
}

/** A card on a shelf: a picture, a name, one line under it and a small menu in the corner. */
@Composable
private fun TrShelfCard(
    selected: Boolean, title: String, subtitle: String, width: Dp, menu: List<TrMenuItem>, onClick: () -> Unit, thumb: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier.width(width).clip(shape)
            .background(if (selected) cs.primaryContainer else glassSurface(cs.surfaceBright))
            .then(if (selected) Modifier.border(3.dp, cs.primary, shape) else Modifier)
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            thumb()
            Text(
                title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                color = if (selected) cs.onPrimaryContainer else cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle, style = MaterialTheme.typography.bodySmall,
                color = if (selected) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (menu.isNotEmpty()) {
            Box(Modifier.align(Alignment.TopEnd).padding(14.dp)) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(cs.surface.copy(alpha = 0.75f)).clickable { open = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.MoreVert, uiL("More", "Ещё"), Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    menu.forEach { m ->
                        DropdownMenuItem(
                            text = { Text(m.label) },
                            leadingIcon = { Icon(m.icon, null) },
                            onClick = {
                                open = false
                                m.onClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

/** The last slot on the shelf, with a dashed outline. */
@Composable
private fun TrBigPill(label: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.height(56.dp).clip(CircleShape).background(bg).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = fg, maxLines = 1)
    }
}

@Composable
private fun TrNewSlot(label: String, width: Dp, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val line = cs.outline
    Column(
        Modifier.width(width).height(154.dp).clip(RoundedCornerShape(26.dp))
            .drawBehind {
                drawRoundRect(
                    color = line,
                    cornerRadius = CornerRadius(26.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f)))
                )
            }
            .clickable(onClick = onClick).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.Add, null, Modifier.size(30.dp), tint = cs.onSurfaceVariant)
        Text(
            label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant,
            maxLines = 2, textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TrStep(n: Int, title: String, text: String, blob: Color, onBlob: Color, modifier: Modifier) {
    Column(modifier.fillMaxHeight().trCard().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(blob), contentAlignment = Alignment.Center) {
            Text(n.toString(), color = onBlob, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun ThemesCustomTab(
    settings: KeyboardSettings, onNavigate: (SettingsPage) -> Unit, onImport: () -> Unit, onDeleteSkin: (KeyboardPlugin) -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val dark = keyboardIsDark(settings)
    val plugins = PluginRepository.plugins
    val current = PluginRepository.skinPlugin(settings)
    val palette = rememberKeyPalette(settings)
    var tick by remember { mutableIntStateOf(0) }
    val looks = remember(tick) { LookStore.names(context) }
    val rules = remember(tick) { AppLooks.map(context) }
    var naming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    val userSkins = plugins.filter { it.skin != null && !it.builtIn }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(44.dp, 30.dp, 44.dp, 30.dp)).background(cs.inverseSurface)
                .clickable {
                    ThemeEditor.start(ThemeEditor.draftFrom(current, settings, palette, dark), ThemeEditor.copyOptions(current, settings))
                    onNavigate(SettingsPage.THEME_EDITOR)
                }
                .padding(horizontal = 24.dp, vertical = 30.dp)
        ) {
            Text(uiL("Edit current theme", "Изменить текущую тему"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = cs.inverseOnSurface)
            Text(uiL("Background, keys, shape, shadows, font", "Фон, клавиши, форма, тени, шрифт"), style = MaterialTheme.typography.bodyMedium, color = cs.inverseOnSurface)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TrBigPill(uiL("New theme", "Новая тема"), cs.primaryContainer, cs.onPrimaryContainer, Modifier.weight(1f)) {
                ThemeEditor.start(ThemeEditor.blank())
                onNavigate(SettingsPage.THEME_EDITOR)
            }
            TrBigPill(uiL("Import file", "Импорт файла"), cs.tertiaryContainer, cs.onTertiaryContainer, Modifier.weight(1f)) { onImport() }
        }

        TrHeading(uiL("Your themes", "Ваши темы"))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell = (maxWidth - 10.dp) / 2
            // saved looks, then theme files, then the dashed "Save current" slot (null)
            val items: List<Any?> = looks + userSkins + listOf<Any?>(null)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { item ->
                            when (item) {
                                is String -> {
                                    val selected = remember(item, settings) {
                                        val v = LookStore.values(context, item)
                                        v != null && runCatching { KeyboardPrefs.settingsWith(context, v) == settings }.getOrDefault(false)
                                    }
                                    val used = ArrayList<String>()
                                    for ((pkg, look) in rules) if (look == item) used.add(appLabel(context, pkg))
                                    if (settings.dayLook == item) used.add(uiL("Day", "День"))
                                    if (settings.nightLook == item) used.add(uiL("Night", "Ночь"))
                                    TrShelfCard(
                                        selected, item, used.take(2).joinToString(", "), cell,
                                        listOf(TrMenuItem(uiL("Delete", "Удалить"), Icons.Rounded.DeleteOutline) { confirmDelete = item }),
                                        {
                                            LookStore.applyNow(context, item)
                                            Toast.makeText(context, tr("Applied: {0}", item), Toast.LENGTH_SHORT).show()
                                        }
                                    ) { LookThumb(item, settings, Modifier.fillMaxWidth().height(84.dp)) }
                                }
                                is KeyboardPlugin -> TrShelfCard(
                                    settings.skinPlugin == item.id, tr(item.name), "", cell,
                                    listOf(
                                        TrMenuItem(uiL("Edit", "Изменить"), Icons.Rounded.Edit) {
                                            val json = ThemeEditor.load(context, item)
                                            if (json != null) {
                                                ThemeEditor.start(json)
                                                onNavigate(SettingsPage.THEME_EDITOR)
                                            }
                                        },
                                        TrMenuItem(uiL("Share", "Поделиться"), Icons.Rounded.Share) { ThemeEditor.share(context, item) },
                                        TrMenuItem(uiL("Delete", "Удалить"), Icons.Rounded.DeleteOutline) { onDeleteSkin(item) }
                                    ),
                                    { ThemeEditor.apply(context, item.id) }
                                ) { BakedSkinPreview(item.id, item, settings, dark, Modifier.fillMaxWidth().height(84.dp)) }
                                else -> TrNewSlot(uiL("Save current", "Сохранить текущую"), cell) { naming = true }
                            }
                        }
                    }
                }
            }
        }
    }

    if (naming) NameDialog("Name this theme", { naming = false }) { name ->
        naming = false
        if (LookStore.save(context, name)) {
            tick++
            Toast.makeText(context, tr("Saved: {0}. Use it in Themes by app and time", LookStore.clean(name)), Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, tr("Could not save: empty name or too many looks"), Toast.LENGTH_LONG).show()
        }
    }
    confirmDelete?.let { n ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(tr("Удалить «{0}»?", n)) },
            text = { Text(tr("Apps and day or night themes that use this look go back to your normal theme.")) },
            confirmButton = {
                Button(onClick = { LookStore.delete(context, n); confirmDelete = null; tick++ }) { Text(tr("Удалить")) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(tr("Отмена")) } }
        )
    }
}

// ------------------------------------------------------------------------------------------------ Auto tab

@Composable
private fun TrDayNightTile(night: Boolean, look: String, settings: KeyboardSettings, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(26.dp)).background(cs.surfaceContainer).clickable(onClick = onClick).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        LookThumb(look, settings, Modifier.fillMaxWidth().height(60.dp))
        Text(if (night) uiL("Night", "Ночь") else uiL("Day", "День"), Modifier.padding(start = 6.dp, top = 4.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(lookName(look), Modifier.padding(start = 6.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TrAppRow(label: String, look: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(cs.surfaceContainer).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("$look \u203A", Modifier.widthIn(max = 150.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = cs.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TrSwitchHead(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Themes by app and by time of day: one card for each, and the rule that an app's own theme wins. */
@Composable
internal fun AutoThemesPage(settings: KeyboardSettings) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var tick by remember { mutableIntStateOf(0) }
    val looks = remember(tick) { LookStore.names(context) }
    val rules = remember(tick) { AppLooks.map(context) }
    val labels = remember(rules) { rules.keys.associateWith { appLabel(context, it) } }
    var addingApp by remember { mutableStateOf(false) }
    var ruleApp by remember { mutableStateOf<String?>(null) }
    var pickDay by remember { mutableStateOf(false) }
    var pickNight by remember { mutableStateOf(false) }
    fun putB(k: String, v: Boolean) = KeyboardPrefs.edit(context) { putBoolean(k, v) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.fillMaxWidth().trCard(radius = 32.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TrSwitchHead(
                uiL("Day and night", "День и ночь"),
                when (settings.dayNightMode) {
                    "SYSTEM" -> uiL("Follows your phone\u2019s dark mode", "Как тёмный режим телефона")
                    "SUNSET" -> uiL("Changes at sunset", "Меняется на закате")
                    else -> uiL("Changes at set times", "Меняется по времени")
                },
                settings.dayNight
            ) { putB("day_night", it) }
            if (settings.dayNight) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrDayNightTile(false, settings.dayLook, settings, Modifier.weight(1f)) { pickDay = true }
                    TrDayNightTile(true, settings.nightLook, settings, Modifier.weight(1f)) { pickNight = true }
                }
                TrSegments(
                    listOf("TIMES" to uiL("By time", "По времени"), "SUNSET" to uiL("By sunset", "По закату"), "SYSTEM" to uiL("System", "Система")),
                    settings.dayNightMode, track = cs.surfaceContainer
                ) { m -> KeyboardPrefs.edit(context) { putString("day_night_mode", m) } }
                if (looks.isEmpty()) Text(
                    uiL("No saved themes yet. Open Custom and tap Save current.", "Сохранённых тем пока нет. Откройте «Свои» и сохраните тему."),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                )
            }
        }

        if (settings.dayNight && settings.dayNightMode != "SYSTEM") {
            SettingsSection(null) {
                SliderItem(
                    Icons.Rounded.LightMode, if (settings.dayNightMode == "SUNSET") "Day starts (if sunset is unknown)" else "Day starts",
                    settings.dayStartMin.toFloat(), 0f..1425f, { hhmm(it.roundToInt()) },
                    { v -> KeyboardPrefs.edit(context) { putInt("day_start_min", (v / 15f).roundToInt() * 15) } }, steps = 94
                )
                SliderItem(
                    Icons.Rounded.DarkMode, if (settings.dayNightMode == "SUNSET") "Night starts (if sunset is unknown)" else "Night starts",
                    settings.nightStartMin.toFloat(), 0f..1425f, { hhmm(it.roundToInt()) },
                    { v -> KeyboardPrefs.edit(context) { putInt("night_start_min", (v / 15f).roundToInt() * 15) } }, steps = 94
                )
                if (settings.dayNightMode == "SUNSET") {
                    var ll by remember { mutableStateOf(settings.sunLatLon) }
                    val parsed = SunTimes.parseLatLon(ll)
                    GroupItem {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("Your place: latitude and longitude, for example 7.2, 124.2"), style = MaterialTheme.typography.bodyMedium)
                            OutlinedTextField(
                                value = ll,
                                onValueChange = {
                                    ll = it.take(30)
                                    KeyboardPrefs.edit(context) { putString("sun_lat_lon", ll) }
                                },
                                singleLine = true, isError = ll.isNotBlank() && parsed == null,
                                placeholder = { Text("7.2, 124.2") }, modifier = Modifier.fillMaxWidth()
                            )
                            val day = if (parsed != null) AutoLook.sunToday(settings.copy(sunLatLon = ll)) else null
                            Text(
                                if (day != null) tr("Today: sunrise {0}, sunset {1}", hhmm(day.sunrise), hhmm(day.sunset))
                                else tr("The numbers stay on this phone. Without them the times above are used."),
                                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Column(Modifier.fillMaxWidth().trCard(radius = 32.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TrSwitchHead(uiL("Theme for each app", "Тема для каждого приложения"), uiL("Wins over day and night", "Важнее дня и ночи"), settings.perAppThemes) { putB("per_app_themes", it) }
            if (settings.perAppThemes) {
                for ((pkg, look) in rules) {
                    TrAppRow(labels[pkg] ?: pkg, lookName(look)) { ruleApp = pkg }
                }
                TrBigPill("+ " + uiL("Add app", "Добавить приложение"), cs.primaryContainer, cs.onPrimaryContainer, Modifier.fillMaxWidth()) { addingApp = true }
            }
        }
    }

    if (addingApp) AppPickerDialog({ addingApp = false }) { pkg ->
        addingApp = false
        ruleApp = pkg
    }
    ruleApp?.let { pkg ->
        LookPickerDialog(
            appLabel(context, pkg), looks, allowBase = true, allowNone = pkg in rules, noneLabel = "Remove the rule",
            onDismiss = { ruleApp = null }
        ) { picked ->
            AppLooks.set(context, pkg, picked)
            ruleApp = null
            tick++
        }
    }
    if (pickDay) LookPickerDialog("Day theme", looks, allowBase = true, allowNone = false, noneLabel = "", onDismiss = { pickDay = false }) {
        KeyboardPrefs.edit(context) { putString("day_look", it ?: "") }
        pickDay = false
    }
    if (pickNight) LookPickerDialog("Night theme", looks, allowBase = true, allowNone = false, noneLabel = "", onDismiss = { pickNight = false }) {
        KeyboardPrefs.edit(context) { putString("night_look", it ?: "") }
        pickNight = false
    }
}
