package com.example.ui.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AppSettings
import com.example.domain.DecimalPrecision
import com.example.domain.HistoryAutoDelete
import com.example.domain.SeparatorStyle
import com.example.domain.ThemeMode
import com.example.ui.CalculatorAction

/**
 * Full-screen Material 3 Settings view covering appearance, feedback, formatting,
 * history behavior, and display options.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onAction: (CalculatorAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showPrecisionDialog by rememberSaveable { mutableStateOf(false) }
    var showSeparatorDialog by rememberSaveable { mutableStateOf(false) }
    var showAutoDeleteDialog by rememberSaveable { mutableStateOf(false) }

    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.title_settings),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Appearance section
                SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                    SettingsChoiceRow(
                        icon = Icons.Outlined.Palette,
                        title = stringResource(R.string.setting_theme),
                        valueLabel = themeModeLabel(settings.themeMode),
                        onClick = { showThemeDialog = true },
                        tag = "setting_theme_row"
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Outlined.BrightnessAuto,
                        title = stringResource(R.string.setting_dynamic_color),
                        subtitle = if (supportsDynamicColor) {
                            stringResource(R.string.setting_dynamic_color_desc)
                        } else {
                            stringResource(R.string.setting_dynamic_color_unavailable)
                        },
                        checked = settings.dynamicColor && supportsDynamicColor,
                        enabled = supportsDynamicColor,
                        onCheckedChange = { onAction(CalculatorAction.SetDynamicColor(it)) },
                        tag = "setting_dynamic_color_switch"
                    )
                }

                // Feedback section
                SettingsSection(title = stringResource(R.string.settings_section_feedback)) {
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Vibration,
                        title = stringResource(R.string.setting_haptics),
                        subtitle = stringResource(R.string.setting_haptics_desc),
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { onAction(CalculatorAction.SetHapticsEnabled(it)) },
                        tag = "setting_haptics_switch"
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.AutoMirrored.Outlined.VolumeUp,
                        title = stringResource(R.string.setting_sound),
                        subtitle = stringResource(R.string.setting_sound_desc),
                        checked = settings.soundEnabled,
                        onCheckedChange = { onAction(CalculatorAction.SetSoundEnabled(it)) },
                        tag = "setting_sound_switch"
                    )
                }

                // Formatting section
                SettingsSection(title = stringResource(R.string.settings_section_formatting)) {
                    SettingsChoiceRow(
                        icon = Icons.Outlined.Pin,
                        title = stringResource(R.string.setting_precision),
                        valueLabel = precisionLabel(settings.decimalPrecision),
                        onClick = { showPrecisionDialog = true },
                        tag = "setting_precision_row"
                    )
                    SettingsDivider()
                    SettingsChoiceRow(
                        icon = Icons.Outlined.FormatListNumbered,
                        title = stringResource(R.string.setting_thousands_separator),
                        valueLabel = separatorLabel(settings.separatorStyle),
                        onClick = { showSeparatorDialog = true },
                        tag = "setting_separator_row"
                    )
                }

                // History section
                SettingsSection(title = stringResource(R.string.settings_section_history)) {
                    SettingsSwitchRow(
                        icon = Icons.Outlined.History,
                        title = stringResource(R.string.setting_history_enabled),
                        subtitle = stringResource(R.string.setting_history_enabled_desc),
                        checked = settings.historyEnabled,
                        onCheckedChange = { onAction(CalculatorAction.SetHistoryEnabled(it)) },
                        tag = "setting_history_enabled_switch"
                    )
                    SettingsDivider()
                    SettingsChoiceRow(
                        icon = Icons.Outlined.AutoDelete,
                        title = stringResource(R.string.setting_auto_delete),
                        valueLabel = autoDeleteLabel(settings.historyAutoDelete),
                        onClick = { showAutoDeleteDialog = true },
                        tag = "setting_auto_delete_row"
                    )
                }

                // Display section
                SettingsSection(title = stringResource(R.string.settings_section_display)) {
                    SettingsSwitchRow(
                        icon = Icons.Outlined.LightMode,
                        title = stringResource(R.string.setting_keep_screen_on),
                        subtitle = stringResource(R.string.setting_keep_screen_on_desc),
                        checked = settings.keepScreenOn,
                        onCheckedChange = { onAction(CalculatorAction.SetKeepScreenOn(it)) },
                        tag = "setting_keep_screen_on_switch"
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showThemeDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.setting_theme),
            options = ThemeMode.entries,
            selected = settings.themeMode,
            labelFor = { themeModeLabel(it) },
            onSelect = {
                onAction(CalculatorAction.SetThemeMode(it))
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showPrecisionDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.setting_precision),
            options = DecimalPrecision.entries,
            selected = settings.decimalPrecision,
            labelFor = { precisionLabel(it) },
            onSelect = {
                onAction(CalculatorAction.SetDecimalPrecision(it))
                showPrecisionDialog = false
            },
            onDismiss = { showPrecisionDialog = false }
        )
    }

    if (showSeparatorDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.setting_thousands_separator),
            options = SeparatorStyle.entries,
            selected = settings.separatorStyle,
            labelFor = { separatorLabel(it) },
            onSelect = {
                onAction(CalculatorAction.SetSeparatorStyle(it))
                showSeparatorDialog = false
            },
            onDismiss = { showSeparatorDialog = false }
        )
    }

    if (showAutoDeleteDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.setting_auto_delete),
            options = HistoryAutoDelete.entries,
            selected = settings.historyAutoDelete,
            labelFor = { autoDeleteLabel(it) },
            onSelect = {
                onAction(CalculatorAction.SetHistoryAutoDelete(it))
                showAutoDeleteDialog = false
            },
            onDismiss = { showAutoDeleteDialog = false }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    )
}

@Composable
private fun SettingsChoiceRow(
    icon: ImageVector,
    title: String,
    valueLabel: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            },
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                }
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                }
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelFor: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column {
                options.forEach { option ->
                    val isSelected = option == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = isSelected,
                                onClick = { onSelect(option) },
                                role = Role.RadioButton
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
    ThemeMode.AMOLED -> stringResource(R.string.theme_amoled)
}

@Composable
private fun precisionLabel(precision: DecimalPrecision): String = when (precision) {
    DecimalPrecision.AUTO -> stringResource(R.string.precision_auto)
    DecimalPrecision.FIXED_2 -> stringResource(R.string.precision_2)
    DecimalPrecision.FIXED_4 -> stringResource(R.string.precision_4)
    DecimalPrecision.FIXED_6 -> stringResource(R.string.precision_6)
    DecimalPrecision.FIXED_8 -> stringResource(R.string.precision_8)
}

@Composable
private fun separatorLabel(style: SeparatorStyle): String = when (style) {
    SeparatorStyle.INDIAN -> stringResource(R.string.separator_indian)
    SeparatorStyle.LOCALE -> stringResource(R.string.separator_locale)
    SeparatorStyle.COMMA -> stringResource(R.string.separator_comma)
    SeparatorStyle.SPACE -> stringResource(R.string.separator_space)
    SeparatorStyle.PERIOD -> stringResource(R.string.separator_period)
    SeparatorStyle.NONE -> stringResource(R.string.separator_none)
}

@Composable
private fun autoDeleteLabel(policy: HistoryAutoDelete): String = when (policy) {
    HistoryAutoDelete.NEVER -> stringResource(R.string.auto_delete_never)
    HistoryAutoDelete.DAYS_7 -> stringResource(R.string.auto_delete_7)
    HistoryAutoDelete.DAYS_30 -> stringResource(R.string.auto_delete_30)
}
