package rkr.simplekeyboard.inputmethod.latin.settings.compose

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Expand
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardAlt
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import rkr.simplekeyboard.inputmethod.R
import rkr.simplekeyboard.inputmethod.keyboard.KeyboardTheme
import rkr.simplekeyboard.inputmethod.latin.settings.Settings

enum class SettingsTab(val labelRes: Int, val icon: ImageVector) {
    HOME(R.string.nav_home, Icons.Rounded.Home),
    STYLE(R.string.nav_appearance, Icons.Rounded.Palette),
    TYPING(R.string.nav_typing, Icons.Rounded.Tune),
    LANGUAGES(R.string.nav_languages, Icons.Rounded.Language)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3eSettingsApp(viewModel: SettingsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(SettingsTab.HOME) }
    var showAddLanguageSheet by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Keyboard,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.english_ime_name),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    },
                    actions = {
                        val context = LocalContext.current
                        FilledTonalButton(
                            onClick = { showImePicker(context) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .testTag("topbar_switch_ime")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardAlt,
                                contentDescription = stringResource(R.string.change_keyboard),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.setup_select_keyboard),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        SettingsTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (activeTab == SettingsTab.LANGUAGES) {
                    ExtendedFloatingActionButton(
                        onClick = { showAddLanguageSheet = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.add_language)) },
                        modifier = Modifier.testTag("fab_add_language")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        SettingsTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)

                    when (activeTab) {
                        SettingsTab.HOME -> HomeTab(
                            state = state,
                            viewModel = viewModel,
                            onNavigateTab = { activeTab = it },
                            modifier = contentModifier
                        )
                        SettingsTab.STYLE -> StyleTab(
                            state = state,
                            viewModel = viewModel,
                            modifier = contentModifier
                        )
                        SettingsTab.TYPING -> TypingTab(
                            state = state,
                            viewModel = viewModel,
                            modifier = contentModifier
                        )
                        SettingsTab.LANGUAGES -> LanguagesTab(
                            state = state,
                            viewModel = viewModel,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }

    if (showAddLanguageSheet) {
        AddLanguageSheet(
            availableLanguages = state.availableLanguages,
            onDismiss = { showAddLanguageSheet = false },
            onSelectLocale = { locale ->
                viewModel.addLanguage(locale)
                showAddLanguageSheet = false
            }
        )
    }
}

@Composable
private fun HomeTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onNavigateTab: (SettingsTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var playgroundText by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SetupHeroCard(
                isEnabled = state.isImeEnabled,
                isSelected = state.isImeSelected,
                onOpenSystemSettings = { openSystemInputSettings(context) },
                onSelectKeyboard = { showImePicker(context) }
            )
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.typing_playground_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (playgroundText.isNotEmpty()) {
                            TextButton(onClick = { playgroundText = "" }) {
                                Text(stringResource(R.string.remove))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = playgroundText,
                        onValueChange = { playgroundText = it },
                        placeholder = { Text(stringResource(R.string.typing_playground_hint)) },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("typing_playground_input")
                    )
                }
            }
        }

        item {
            SectionHeader("Quick controls")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickToggleCard(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.show_toolbar),
                    checked = state.showToolbar,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_toggle_toolbar"
                ) { viewModel.setBooleanPref(Settings.PREF_SHOW_TOOLBAR, !state.showToolbar) }

                QuickToggleCard(
                    icon = Icons.Rounded.Pin,
                    title = stringResource(R.string.show_number_row),
                    checked = state.showNumberRow,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_toggle_number_row"
                ) { viewModel.setBooleanPref(Settings.PREF_SHOW_NUMBER_ROW, !state.showNumberRow) }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickToggleCard(
                    icon = Icons.Rounded.ContentPaste,
                    title = stringResource(R.string.clipboard_history),
                    checked = state.clipboardHistoryEnabled,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_toggle_clipboard"
                ) { viewModel.setBooleanPref(Settings.PREF_CLIPBOARD_HISTORY, !state.clipboardHistoryEnabled) }

                QuickToggleCard(
                    icon = Icons.Rounded.PhonelinkSetup,
                    title = stringResource(R.string.one_handed_mode_title),
                    checked = state.oneHandedMode != Settings.ONE_HANDED_OFF,
                    modifier = Modifier.weight(1f),
                    testTag = "quick_toggle_one_handed"
                ) {
                    val next = if (state.oneHandedMode == Settings.ONE_HANDED_OFF) {
                        Settings.ONE_HANDED_RIGHT
                    } else {
                        Settings.ONE_HANDED_OFF
                    }
                    viewModel.setOneHandedMode(next)
                }
            }
        }

        item {
            SectionHeader("Customize")
            ExpressiveSettingsGroup {
                ExpressiveActionRow(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.settings_screen_appearance),
                    subtitle = "Material You themes, key shape & height",
                    trailingBadge = "${state.keyboardHeightPercent}%",
                    testTag = "home_jump_style"
                ) { onNavigateTab(SettingsTab.STYLE) }
                ExpressiveDivider()
                ExpressiveActionRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.select_language),
                    subtitle = state.enabledLanguages.joinToString(", ") { it.displayName },
                    trailingBadge = "${state.enabledLanguages.size}",
                    testTag = "home_jump_languages"
                ) { onNavigateTab(SettingsTab.LANGUAGES) }
            }
        }
    }
}

@Composable
private fun SetupHeroCard(
    isEnabled: Boolean,
    isSelected: Boolean,
    onOpenSystemSettings: () -> Unit,
    onSelectKeyboard: () -> Unit
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
        )
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(gradient)
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isEnabled && isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (isEnabled && isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isEnabled && isSelected -> stringResource(R.string.setup_ready_badge)
                                isEnabled -> stringResource(R.string.setup_step_switch_title)
                                else -> stringResource(R.string.setup_step_enable_title)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isEnabled && isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }

            if (!isEnabled) {
                Text(
                    text = stringResource(R.string.setup_step_enable_desc),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Button(
                    onClick = onOpenSystemSettings,
                    modifier = Modifier.testTag("setup_enable_button")
                ) {
                    Text(stringResource(R.string.setup_open_settings))
                }
            } else if (!isSelected) {
                Text(
                    text = stringResource(R.string.setup_step_switch_desc),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Button(
                    onClick = onSelectKeyboard,
                    modifier = Modifier.testTag("setup_select_button")
                ) {
                    Text(stringResource(R.string.setup_select_keyboard))
                }
            } else {
                Text(
                    text = "Expressive Material You styling, emoji & kaomoji search, clipboard history, one-handed mode, and text editing are ready.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun QuickToggleCard(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        color = if (checked) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        tonalElevation = if (checked) 3.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = if (checked) "ON" else "OFF",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun StyleTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            KeyboardLivePreviewCard(state = state)
        }

        item {
            SectionHeader(stringResource(R.string.settings_screen_theme))
            ThemeCarousel(
                selectedThemeId = state.themeId,
                hasCustomColor = state.hasCustomColor,
                customColor = state.customColor,
                onSelectTheme = { viewModel.setThemeId(it) }
            )
        }

        item {
            CustomColorPickerCard(
                enabled = state.customColorSupport && !state.restrictedKeys.contains(Settings.PREF_KEYBOARD_COLOR),
                hasCustomColor = state.hasCustomColor,
                customColor = state.customColor,
                onSelectColor = { viewModel.setCustomColor(it) },
                onResetDefault = { viewModel.clearCustomColor() }
            )
        }

        item {
            SectionHeader("M3 Expressive keys")
            ExpressiveSettingsGroup {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SegmentedPillSelector(
                        title = stringResource(R.string.key_shape_title),
                        options = listOf(
                            Settings.SHAPE_ROUNDED to stringResource(R.string.key_shape_rounded),
                            Settings.SHAPE_SQUIRCLE to stringResource(R.string.key_shape_squircle),
                            Settings.SHAPE_PILL to stringResource(R.string.key_shape_pill)
                        ),
                        selected = state.keyShape,
                        onSelect = { viewModel.setKeyShape(it) }
                    )

                    SegmentedPillSelector(
                        title = stringResource(R.string.one_handed_mode_title),
                        options = listOf(
                            Settings.ONE_HANDED_OFF to stringResource(R.string.one_handed_off),
                            Settings.ONE_HANDED_LEFT to stringResource(R.string.one_handed_left),
                            Settings.ONE_HANDED_RIGHT to stringResource(R.string.one_handed_right)
                        ),
                        selected = state.oneHandedMode,
                        onSelect = { viewModel.setOneHandedMode(it) }
                    )
                }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Layers,
                    title = stringResource(R.string.key_elevation_title),
                    subtitle = stringResource(R.string.key_elevation_summary),
                    checked = state.keyElevation,
                    enabled = state.themeId == KeyboardTheme.THEME_ID_M3E ||
                        state.themeId == KeyboardTheme.THEME_ID_M3E_BORDERLESS,
                    testTag = "switch_key_elevation"
                ) { viewModel.setKeyElevation(it) }
            }
        }

        item {
            SectionHeader("Size & spacing")
            ExpressiveSettingsGroup {
                ExpressiveSliderRow(
                    icon = Icons.Rounded.Height,
                    title = stringResource(R.string.prefs_keyboard_height_settings),
                    valueLabel = "${state.keyboardHeightPercent}%",
                    value = state.keyboardHeightPercent.toFloat(),
                    valueRange = 50f..150f,
                    steps = 19,
                    enabled = !state.restrictedKeys.contains(Settings.PREF_KEYBOARD_HEIGHT),
                    onValueChangeFinished = { viewModel.setKeyboardHeightPercent(it.toInt()) },
                    onResetDefault = { viewModel.resetKeyboardHeight() }
                )
                ExpressiveDivider()
                ExpressiveSliderRow(
                    icon = Icons.Rounded.DragHandle,
                    title = stringResource(R.string.prefs_bottom_offset_portrait_settings),
                    valueLabel = "${state.bottomOffsetDp} dp",
                    value = state.bottomOffsetDp.toFloat(),
                    valueRange = 0f..100f,
                    steps = 0,
                    enabled = !state.restrictedKeys.contains(Settings.PREF_BOTTOM_OFFSET_PORTRAIT),
                    onValueChangeFinished = { viewModel.setBottomOffsetDp(it.toInt()) },
                    onResetDefault = { viewModel.resetBottomOffset() }
                )
            }
        }
    }
}

@Composable
private fun TypingTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val privacyUrl = stringResource(R.string.privacy_policy_url)
    val licenseUrl = stringResource(R.string.license_url)
    val languageDictLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importLanguageDictionary(state.activeDictLocale, it) }
    }
    val emojiDictLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importEmojiDictionary(it) }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Smart typing & Gboard tools")
            ExpressiveSettingsGroup {
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Gesture,
                    title = stringResource(R.string.glide_typing_title),
                    subtitle = stringResource(R.string.glide_typing_summary),
                    checked = state.glideTyping,
                    testTag = "switch_glide_typing"
                ) { viewModel.setBooleanPref(Settings.PREF_GLIDE_TYPING, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Spellcheck,
                    title = stringResource(R.string.word_suggestions_title),
                    subtitle = stringResource(R.string.word_suggestions_summary),
                    checked = state.wordSuggestions,
                    testTag = "switch_word_suggestions"
                ) { viewModel.setBooleanPref(Settings.PREF_WORD_SUGGESTIONS, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.EmojiEmotions,
                    title = stringResource(R.string.emoji_suggestions_title),
                    subtitle = stringResource(R.string.emoji_suggestions_summary),
                    checked = state.emojiSuggestions,
                    enabled = state.wordSuggestions,
                    testTag = "switch_emoji_suggestions"
                ) { viewModel.setBooleanPref(Settings.PREF_EMOJI_SUGGESTIONS, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.SpaceBar,
                    title = stringResource(R.string.auto_space_suggestion_title),
                    subtitle = stringResource(R.string.auto_space_suggestion_summary),
                    checked = state.autoSpaceSuggestion,
                    enabled = state.wordSuggestions,
                    testTag = "switch_auto_space_suggestion"
                ) { viewModel.setBooleanPref(Settings.PREF_AUTO_SPACE_SUGGESTION, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.show_toolbar),
                    subtitle = stringResource(R.string.show_toolbar_summary),
                    checked = state.showToolbar,
                    testTag = "switch_show_toolbar"
                ) { viewModel.setBooleanPref(Settings.PREF_SHOW_TOOLBAR, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.ContentPaste,
                    title = stringResource(R.string.clipboard_history),
                    subtitle = stringResource(R.string.clipboard_history_summary),
                    checked = state.clipboardHistoryEnabled,
                    testTag = "switch_clipboard_history"
                ) { viewModel.setBooleanPref(Settings.PREF_CLIPBOARD_HISTORY, it) }
                AnimatedVisibility(visible = state.clipboardItemCount > 0) {
                    Column {
                        ExpressiveDivider()
                        ExpressiveActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            title = stringResource(R.string.clear_clipboard_history),
                            trailingBadge = "${state.clipboardItemCount}",
                            testTag = "action_clear_clipboard"
                        ) { viewModel.clearClipboardHistory() }
                    }
                }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.SpaceBar,
                    title = stringResource(R.string.double_space_period),
                    subtitle = stringResource(R.string.double_space_period_summary),
                    checked = state.doubleSpacePeriod,
                    testTag = "switch_double_space_period"
                ) { viewModel.setBooleanPref(Settings.PREF_DOUBLE_SPACE_PERIOD, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Pin,
                    title = stringResource(R.string.show_number_row),
                    checked = state.showNumberRow,
                    testTag = "switch_number_row"
                ) { viewModel.setBooleanPref(Settings.PREF_SHOW_NUMBER_ROW, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.FormatSize,
                    title = stringResource(R.string.show_special_chars),
                    checked = state.showSpecialChars,
                    testTag = "switch_special_chars"
                ) { viewModel.setBooleanPref(Settings.PREF_SHOW_SPECIAL_CHARS, it) }
            }
        }

        item {
            SectionHeader(stringResource(R.string.dictionaries_section_title))
            ExpressiveSettingsGroup {
                if (state.isImportingDictionary) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                AnimatedVisibility(visible = state.dictionaryStatusMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.dismissDictionaryStatus() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = state.dictionaryStatusMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = stringResource(R.string.ic_close_desc),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (state.enabledLanguages.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.enabledLanguages.forEach { lang ->
                            FilterChip(
                                selected = lang.locale == state.activeDictLocale,
                                onClick = { viewModel.selectDictionaryTargetLocale(lang.locale) },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    ExpressiveDivider()
                }
                ExpressiveActionRow(
                    icon = Icons.Rounded.UploadFile,
                    title = stringResource(R.string.import_language_dict_title),
                    subtitle = "${state.activeDictDisplayName} • ${stringResource(R.string.import_language_dict_summary)}",
                    trailingBadge = if (state.importedDictWordCount > 0) "${state.importedDictWordCount}" else null,
                    testTag = "action_import_language_dict"
                ) {
                    languageDictLauncher.launch(arrayOf("text/*", "application/json", "*/*"))
                }
                AnimatedVisibility(visible = state.importedDictWordCount > 0) {
                    Column {
                        ExpressiveDivider()
                        ExpressiveActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            title = stringResource(R.string.clear_language_dict_title),
                            subtitle = state.activeDictDisplayName,
                            testTag = "action_clear_language_dict"
                        ) { viewModel.clearLanguageDictionary(state.activeDictLocale) }
                    }
                }
                AnimatedVisibility(visible = state.learnedWordCount > 0) {
                    Column {
                        ExpressiveDivider()
                        ExpressiveActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            title = stringResource(R.string.clear_learned_words_title),
                            trailingBadge = "${state.learnedWordCount}",
                            testTag = "action_clear_learned_words"
                        ) { viewModel.clearLearnedWords() }
                    }
                }
                ExpressiveDivider()
                ExpressiveActionRow(
                    icon = Icons.Rounded.EmojiEmotions,
                    title = stringResource(R.string.import_emoji_dict_title),
                    subtitle = stringResource(R.string.import_emoji_dict_summary),
                    trailingBadge = if (state.importedEmojiCount > 0) "${state.importedEmojiCount}" else null,
                    testTag = "action_import_emoji_dict"
                ) {
                    emojiDictLauncher.launch(arrayOf("text/*", "application/json", "*/*"))
                }
                AnimatedVisibility(visible = state.importedEmojiCount > 0) {
                    Column {
                        ExpressiveDivider()
                        ExpressiveActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            title = stringResource(R.string.clear_emoji_dict_title),
                            testTag = "action_clear_emoji_dict"
                        ) { viewModel.clearEmojiDictionary() }
                    }
                }
            }
        }

        item {
            SectionHeader("Gestures & input")
            ExpressiveSettingsGroup {
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Swipe,
                    title = stringResource(R.string.space_swipe),
                    checked = state.spaceSwipe,
                    testTag = "switch_space_swipe"
                ) { viewModel.setBooleanPref(Settings.PREF_SPACE_SWIPE, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Backspace,
                    title = stringResource(R.string.delete_swipe),
                    checked = state.deleteSwipe,
                    testTag = "switch_delete_swipe"
                ) { viewModel.setBooleanPref(Settings.PREF_DELETE_SWIPE, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.TextFields,
                    title = stringResource(R.string.auto_cap),
                    subtitle = stringResource(R.string.auto_cap_summary),
                    checked = state.autoCap,
                    testTag = "switch_auto_cap"
                ) { viewModel.setBooleanPref(Settings.PREF_AUTO_CAP, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.show_language_switch_key),
                    checked = state.showLanguageSwitchKey,
                    testTag = "switch_lang_key"
                ) { viewModel.setBooleanPref(Settings.PREF_SHOW_LANGUAGE_SWITCH_KEY, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.KeyboardAlt,
                    title = stringResource(R.string.pref_enable_ime_switch),
                    checked = state.enableImeSwitch,
                    enabled = state.showLanguageSwitchKey,
                    testTag = "switch_ime_switch"
                ) { viewModel.setBooleanPref(Settings.PREF_ENABLE_IME_SWITCH, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Expand,
                    title = stringResource(R.string.pref_use_on_screen),
                    subtitle = stringResource(R.string.pref_use_on_screen_summary),
                    checked = state.useOnScreen,
                    testTag = "switch_use_on_screen"
                ) { viewModel.setBooleanPref(Settings.PREF_USE_ON_SCREEN, it) }
            }
        }

        item {
            SectionHeader(stringResource(R.string.settings_screen_key_press))
            ExpressiveSettingsGroup {
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Vibration,
                    title = stringResource(R.string.vibrate_on_keypress),
                    checked = state.vibrateOn,
                    testTag = "switch_vibrate"
                ) { viewModel.setBooleanPref(Settings.PREF_VIBRATE_ON, it) }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.VolumeUp,
                    title = stringResource(R.string.sound_on_keypress),
                    checked = state.soundOn,
                    testTag = "switch_sound"
                ) { viewModel.setBooleanPref(Settings.PREF_SOUND_ON, it) }
                AnimatedVisibility(visible = state.soundOn) {
                    Column {
                        ExpressiveDivider()
                        ExpressiveSliderRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = stringResource(R.string.prefs_keypress_sound_volume_settings),
                            valueLabel = "${state.soundVolumePercent}%",
                            value = state.soundVolumePercent.toFloat(),
                            valueRange = 0f..100f,
                            steps = 0,
                            onValueChangeFinished = { viewModel.setSoundVolumePercent(it.toInt()) }
                        )
                    }
                }
                ExpressiveDivider()
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.TouchApp,
                    title = stringResource(R.string.popup_on_keypress),
                    checked = state.popupOn,
                    testTag = "switch_popup"
                ) { viewModel.setBooleanPref(Settings.PREF_POPUP_ON, it) }
                ExpressiveDivider()
                ExpressiveSliderRow(
                    icon = Icons.Rounded.Timer,
                    title = stringResource(R.string.prefs_key_longpress_timeout_settings),
                    valueLabel = "${state.longPressTimeoutMs}ms",
                    value = state.longPressTimeoutMs.toFloat(),
                    valueRange = 100f..700f,
                    steps = 59,
                    onValueChangeFinished = { viewModel.setLongPressTimeoutMs(it.toInt()) },
                    onResetDefault = { viewModel.resetLongPressTimeout() }
                )
            }
        }

        item {
            SectionHeader("About")
            ExpressiveSettingsGroup {
                ExpressiveActionRow(
                    icon = Icons.Rounded.Policy,
                    title = stringResource(R.string.privacy_policy),
                    testTag = "action_privacy_policy"
                ) { openUrl(context, privacyUrl) }
                ExpressiveDivider()
                ExpressiveActionRow(
                    icon = Icons.Rounded.Description,
                    title = stringResource(R.string.license),
                    testTag = "action_license"
                ) { openUrl(context, licenseUrl) }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguagesTab(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    var selectedLanguageForLayout by remember { mutableStateOf<EnabledLanguageItem?>(null) }
    var importTargetLocale by remember { mutableStateOf<String?>(null) }
    val langSheetDictLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val locale = importTargetLocale
        if (uri != null && locale != null) {
            viewModel.importLanguageDictionary(locale, uri)
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(stringResource(R.string.user_languages))
        }

        items(state.enabledLanguages, key = { it.locale }) { lang ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { selectedLanguageForLayout = lang }
                    .testTag("language_card_${lang.locale}"),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = lang.locale.take(2).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = lang.displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val layoutLine = lang.enabledLayouts.joinToString(" • ") { it.layoutDisplayName }
                        val summaryLine = if (lang.importedWordCount > 0) {
                            "$layoutLine • ${lang.importedWordCount} words"
                        } else {
                            layoutLine
                        }
                        Text(
                            text = summaryLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (state.enabledLanguages.size > 1) {
                        IconButton(
                            onClick = { viewModel.removeLanguage(lang.locale) },
                            modifier = Modifier.testTag("remove_lang_${lang.locale}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = stringResource(R.string.remove_language),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    val currentTarget = selectedLanguageForLayout?.let { old ->
        state.enabledLanguages.firstOrNull { it.locale == old.locale }
    }
    if (currentTarget != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedLanguageForLayout = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.generic_language_layouts, currentTarget.displayName),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(12.dp))
                currentTarget.allSubtypes.forEach { subtype ->
                    val isChecked = currentTarget.enabledLayouts.contains(subtype)
                    val canDisable = currentTarget.enabledLayouts.size > 1
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !isChecked || canDisable) {
                                viewModel.toggleSubtype(subtype, !isChecked)
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = subtype.layoutDisplayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Switch(
                            checked = isChecked,
                            enabled = !isChecked || canDisable,
                            onCheckedChange = { checked -> viewModel.toggleSubtype(subtype, checked) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            importTargetLocale = currentTarget.locale
                            langSheetDictLauncher.launch(arrayOf("text/*", "application/json", "*/*"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.import_language_dict_title))
                    }
                    if (currentTarget.importedWordCount > 0) {
                        TextButton(onClick = { viewModel.clearLanguageDictionary(currentTarget.locale) }) {
                            Text(stringResource(R.string.remove))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddLanguageSheet(
    availableLanguages: List<AvailableLanguageItem>,
    onDismiss: () -> Unit,
    onSelectLocale: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val filtered = remember(availableLanguages, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) availableLanguages
        else availableLanguages.filter {
            it.displayName.lowercase().contains(q) || it.locale.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Text(
                text = stringResource(R.string.add_language),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search languages") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
            ) {
                items(filtered, key = { it.locale }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectLocale(item.locale) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.add),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

private fun openSystemInputSettings(context: Context) {
    val intent = Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

private fun showImePicker(context: Context) {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.showInputMethodPicker()
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
    }
}
