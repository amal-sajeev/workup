package com.workup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.workup.app.domain.AppThemeStyle
import com.workup.app.domain.DistanceUnit
import com.workup.app.domain.NotificationSettings
import com.workup.app.domain.WeightUnit
import com.workup.app.ui.WorkupUiState
import com.workup.app.ui.kinetic.KineticButton
import com.workup.app.ui.kinetic.KineticButtonStyle
import com.workup.app.ui.kinetic.KineticChip
import com.workup.app.ui.kinetic.KineticFlatDivider
import com.workup.app.ui.kinetic.KineticNavRow
import com.workup.app.ui.kinetic.KineticSectionHeader
import com.workup.app.ui.kinetic.PhysicalSlab
import com.workup.app.ui.kinetic.SlabDirection
import com.workup.app.ui.kinetic.SlabVariant
import com.workup.app.ui.kinetic.SubSceneHeader
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupType
import java.util.Locale

/**
 * Zero-scroll Setup directory.
 * Keeps Theme, Animations, and Units 1-tap away; nests Tracking, Notifications, and Data into clean sub-scenes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  state: WorkupUiState,
  onSetThemeStyle: (AppThemeStyle) -> Unit,
  onSetAnimationsEnabled: (Boolean) -> Unit,
  onSetDistanceUnit: (DistanceUnit) -> Unit,
  onSetWeightUnit: (WeightUnit) -> Unit,
  onOpenPreferences: () -> Unit,
  onOpenNotifications: () -> Unit,
  onOpenPrivacyData: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  val prefs = state.snapshot.preferences
  val notif = prefs.notificationSettings

  val activeFeaturesCount = listOf(
    prefs.goalsEnabled,
    prefs.suggestionsEnabled,
    prefs.trendsEnabled,
    prefs.periodComparisonEnabled,
    prefs.recoveryGuidanceEnabled,
    prefs.hideLiveMetricsByDefault,
  ).count { it }

  val notifDetail = if (notif.enabled) {
    String.format(Locale.US, "On • %02d:%02d", notif.preferredHour, notif.preferredMinute)
  } else {
    "Off"
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    KineticSectionHeader(title = "Setup")

    // 1. Appearance, Motion & Units (immediate 1-tap controls)
    PhysicalSlab(
      direction = SlabDirection.LEFT,
      staggerIndex = 0,
      variant = SlabVariant.MINT,
      contentPadding = 12.dp,
    ) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AppThemeStyle.entries.forEach { style ->
          KineticChip(
            label = style.label,
            selected = prefs.themeStyle == style,
            onClick = { onSetThemeStyle(style) },
          )
        }
      }

      Spacer(Modifier.height(10.dp))
      ToggleSettingRow(
        title = "Animations",
        checked = prefs.animationsEnabled,
        onCheckedChange = onSetAnimationsEnabled,
        testTag = "toggle_animations",
      )
      KineticFlatDivider()
      Spacer(Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Units",
          style = WorkupType.RowTitle,
          color = palette.ink,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          DistanceUnit.entries.forEach { unit ->
            KineticChip(
              label = unit.symbol.uppercase(),
              selected = prefs.distanceUnit == unit,
              onClick = { onSetDistanceUnit(unit) },
            )
          }
          WeightUnit.entries.forEach { unit ->
            KineticChip(
              label = unit.symbol.uppercase(),
              selected = prefs.weightUnit == unit,
              onClick = { onSetWeightUnit(unit) },
            )
          }
        }
      }
    }

    // 2. Clean 3-row Settings Directory -> Dedicated Sub-Scenes
    PhysicalSlab(
      direction = SlabDirection.RIGHT,
      staggerIndex = 1,
      variant = SlabVariant.WHITE,
      contentPadding = 0.dp,
    ) {
      KineticNavRow(
        title = "Tracking & display",
        detail = "$activeFeaturesCount of 6 options on",
        cta = "OPEN",
        ctaTestTag = "open_preferences_button",
        onClick = onOpenPreferences,
      )
      KineticFlatDivider()
      KineticNavRow(
        title = "Check-in notifications",
        detail = notifDetail,
        cta = "OPEN",
        ctaStyle = if (notif.enabled) KineticButtonStyle.MINT else KineticButtonStyle.DEFAULT,
        ctaTestTag = "open_notifications_button",
        onClick = onOpenNotifications,
      )
      KineticFlatDivider()
      KineticNavRow(
        title = "Local data & privacy",
        detail = "Backup, restore, export CSV, or wipe",
        cta = "OPEN",
        ctaStyle = KineticButtonStyle.SUBTLE,
        ctaTestTag = "open_privacy_button",
        onClick = onOpenPrivacyData,
      )
    }
  }
}

/**
 * Dedicated Tracking & Display preferences sub-scene (fits on 1 screen, 0 scrolling).
 */
@Composable
fun PreferencesScene(
  state: WorkupUiState,
  onSetGoalsEnabled: (Boolean) -> Unit,
  onSetSuggestionsEnabled: (Boolean) -> Unit,
  onSetTrendsEnabled: (Boolean) -> Unit,
  onSetPeriodComparisonEnabled: (Boolean) -> Unit,
  onSetRecoveryGuidanceEnabled: (Boolean) -> Unit,
  onSetHideLiveMetricsByDefault: (Boolean) -> Unit,
  onBack: () -> Unit,
) {
  val prefs = state.snapshot.preferences

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SubSceneHeader(title = "Tracking & display", onBack = onBack)

    PhysicalSlab(
      direction = SlabDirection.LEFT,
      staggerIndex = 0,
      variant = SlabVariant.WHITE,
    ) {
      ToggleSettingRow("Goal tracking", prefs.goalsEnabled, onSetGoalsEnabled)
      KineticFlatDivider()
      ToggleSettingRow("Workout ideas", prefs.suggestionsEnabled, onSetSuggestionsEnabled)
      KineticFlatDivider()
      ToggleSettingRow("Trend charts", prefs.trendsEnabled, onSetTrendsEnabled)
      KineticFlatDivider()
      ToggleSettingRow("Prior-period comparison", prefs.periodComparisonEnabled, onSetPeriodComparisonEnabled)
      KineticFlatDivider()
      ToggleSettingRow("Recovery notes", prefs.recoveryGuidanceEnabled, onSetRecoveryGuidanceEnabled)
      KineticFlatDivider()
      ToggleSettingRow("Hide live session numbers", prefs.hideLiveMetricsByDefault, onSetHideLiveMetricsByDefault)
    }
  }
}

/**
 * Dedicated Optional Check-in Notifications sub-scene (off by default, fits on 1 screen).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsScene(
  state: WorkupUiState,
  onRequestNotificationToggle: (Boolean) -> Unit,
  onUpdateNotifications: ((NotificationSettings) -> NotificationSettings) -> Unit,
  onBack: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  val notif = state.snapshot.preferences.notificationSettings

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SubSceneHeader(title = "Notifications", onBack = onBack)

    PhysicalSlab(
      direction = SlabDirection.LEFT,
      staggerIndex = 0,
      variant = SlabVariant.WHITE,
    ) {
      ToggleSettingRow(
        title = "Optional check-in notifications",
        checked = notif.enabled,
        onCheckedChange = onRequestNotificationToggle,
        testTag = "toggle_notifications",
      )

      if (notif.enabled) {
        KineticFlatDivider()
        ToggleSettingRow(
          title = "Walk check-in",
          checked = notif.walkCheckInEnabled,
          onCheckedChange = { on -> onUpdateNotifications { it.copy(walkCheckInEnabled = on) } },
        )
        KineticFlatDivider()
        ToggleSettingRow(
          title = "Mobility check-in",
          checked = notif.mobilityCheckInEnabled,
          onCheckedChange = { on -> onUpdateNotifications { it.copy(mobilityCheckInEnabled = on) } },
        )
        KineticFlatDivider()
        ToggleSettingRow(
          title = "Quiet check-in",
          checked = notif.quietCheckInEnabled,
          onCheckedChange = { on -> onUpdateNotifications { it.copy(quietCheckInEnabled = on) } },
        )

        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = String.format(Locale.US, "%02d:%02d", notif.preferredHour, notif.preferredMinute),
            style = WorkupType.DataDisplay,
            color = palette.ink,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KineticButton(
              text = "−1h",
              contentDescription = "Subtract one hour",
              onClick = { onUpdateNotifications { it.copy(preferredHour = (it.preferredHour + 23) % 24) } },
            )
            KineticButton(
              text = "+1h",
              contentDescription = "Add one hour",
              onClick = { onUpdateNotifications { it.copy(preferredHour = (it.preferredHour + 1) % 24) } },
            )
            KineticButton(
              text = "+15m",
              contentDescription = "Add fifteen minutes",
              onClick = { onUpdateNotifications { it.copy(preferredMinute = (it.preferredMinute + 15) % 60) } },
            )
          }
        }

        Spacer(Modifier.height(10.dp))
        val dayLabels = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          dayLabels.forEach { (dayNum, label) ->
            val selected = dayNum in notif.selectedDaysOfWeek
            KineticChip(
              label = label,
              selected = selected,
              onClick = {
                onUpdateNotifications { s ->
                  val next = if (selected) s.selectedDaysOfWeek - dayNum else (s.selectedDaysOfWeek + dayNum).sorted()
                  s.copy(selectedDaysOfWeek = next)
                }
              },
            )
          }
        }
      }
    }
  }
}

/**
 * Dedicated Local Data & Privacy sub-scene with JSON Export, JSON Import/Restore, CSV Export, and Local Wipe.
 */
@Composable
fun PrivacyDataScene(
  onExportJson: () -> Unit,
  onImportJson: () -> Unit,
  onExportCsv: () -> Unit,
  onDeleteAllData: () -> Unit,
  onBack: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  var confirmWipe by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SubSceneHeader(title = "Local data", onBack = onBack)

    PhysicalSlab(
      direction = SlabDirection.LEFT,
      staggerIndex = 0,
      variant = SlabVariant.WHITE,
    ) {
      Text(
        text = "Stored only on this device. No account, no cloud sync, no internet permission.",
        style = WorkupType.Body,
        color = palette.ink2,
      )
      Spacer(Modifier.height(12.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KineticButton(
          text = "EXPORT JSON",
          style = KineticButtonStyle.MINT,
          onClick = onExportJson,
          modifier = Modifier.weight(1f),
        )
        KineticButton(
          text = "IMPORT JSON",
          style = KineticButtonStyle.DEFAULT,
          onClick = onImportJson,
          modifier = Modifier
            .weight(1f)
            .testTag("import_json_button"),
        )
      }
      Spacer(Modifier.height(8.dp))
      KineticButton(
        text = "EXPORT CSV LOG",
        style = KineticButtonStyle.DEFAULT,
        onClick = onExportCsv,
        modifier = Modifier.fillMaxWidth(),
      )
      Spacer(Modifier.height(14.dp))
      KineticFlatDivider()
      Spacer(Modifier.height(12.dp))

      if (!confirmWipe) {
        KineticButton(
          text = "DELETE ALL DATA",
          style = KineticButtonStyle.SUBTLE,
          onClick = { confirmWipe = true },
          modifier = Modifier.fillMaxWidth(),
        )
      } else {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelElevated)
            .border(1.5.dp, palette.border)
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Permanently deletes all local sessions, goals, routines, and settings.",
            style = WorkupType.Body,
            color = palette.ink,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KineticButton(
              text = "DELETE ALL",
              style = KineticButtonStyle.PRIMARY,
              onClick = {
                onDeleteAllData()
                confirmWipe = false
              },
              modifier = Modifier.weight(1f),
            )
            KineticButton(
              text = "CANCEL",
              onClick = { confirmWipe = false },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ToggleSettingRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String? = null,
) {
  val palette = LocalKineticPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = title,
      style = WorkupType.RowTitle,
      color = palette.ink,
      modifier = Modifier
        .weight(1f)
        .padding(end = 10.dp),
    )
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = palette.switchCheckedThumb,
        checkedTrackColor = palette.switchCheckedTrack,
        checkedBorderColor = palette.border,
        uncheckedThumbColor = palette.switchUncheckedThumb,
        uncheckedTrackColor = palette.switchUncheckedTrack,
        uncheckedBorderColor = palette.switchUncheckedBorder,
      ),
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}
