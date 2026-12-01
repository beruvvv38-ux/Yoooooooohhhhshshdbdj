package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.PlotterUiState
import com.example.R
import com.example.grbl.GrblProtocol
import com.example.grbl.JogAxis
import com.example.grbl.PenState
import com.example.grbl.StreamState
import com.example.ui.theme.IndustrialAmber
import com.example.ui.theme.IndustrialAmberDark
import com.example.ui.theme.IndustrialOutline
import com.example.ui.theme.IndustrialSurface
import com.example.ui.theme.IndustrialSurfaceVariant
import com.example.ui.theme.IndustrialTerminalWell
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrecisionCyan
import com.example.ui.theme.PrecisionCyanDark
import com.example.ui.theme.SafetyCrimson
import com.example.ui.theme.SafetyCrimsonBright
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldDark
import com.example.ui.theme.SteelDim
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.SteelWhite
import com.example.usb.ConnectionState
import com.example.usb.UsbDeviceItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsbConnectionPanel(
  uiState: PlotterUiState,
  onSelectDevice: (UsbDeviceItem) -> Unit,
  onRefreshDevices: () -> Unit,
  onSetBaud115200: () -> Unit,
  onToggleConnection: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var dropdownExpanded by remember { mutableStateOf(false) }

  val ledColor =
    when {
      uiState.grblStatus.state.equals("Alarm", ignoreCase = true) -> SafetyCrimsonBright
      uiState.connectionState == ConnectionState.CONNECTED -> SignalEmerald
      uiState.connectionState == ConnectionState.CONNECTING ||
        uiState.connectionState == ConnectionState.REQUESTING_PERMISSION -> IndustrialAmber
      uiState.connectionState == ConnectionState.ERROR -> SafetyCrimsonBright
      else -> SteelDim
    }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(10.dp),
    color = IndustrialSurface,
    border = BorderStroke(1.dp, IndustrialOutline),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // Header bar: Title + Live GRBL State + Coordinates + Baud + Connect
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(ledColor),
          )
          Text(
            text = "GRBL // UGS",
            style = MaterialTheme.typography.titleMedium,
            color = SteelWhite,
            maxLines = 1,
          )
          Surface(
            shape = RoundedCornerShape(4.dp),
            color = ledColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, ledColor.copy(alpha = 0.5f)),
          ) {
            Text(
              text = uiState.grblStatus.state.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = ledColor,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              maxLines = 1,
            )
          }
          val x = uiState.grblStatus.x
          val y = uiState.grblStatus.y
          if (x != null && y != null) {
            Text(
              text = "X:${GrblProtocol.formatNumber(x)} Y:${GrblProtocol.formatNumber(y)}",
              style = MaterialTheme.typography.labelSmall,
              color = PrecisionCyan,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Explicit button to set baud rate to 115200
        OutlinedButton(
          onClick = onSetBaud115200,
          shape = RoundedCornerShape(6.dp),
          border =
            BorderStroke(
              1.dp,
              if (uiState.baudRate == GrblProtocol.DEFAULT_BAUD_RATE) PrecisionCyan else IndustrialOutline,
            ),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor =
                if (uiState.baudRate == GrblProtocol.DEFAULT_BAUD_RATE) PrecisionCyanDark
                else IndustrialSurfaceVariant,
              contentColor = PrecisionCyan,
            ),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          modifier = Modifier.height(48.dp).testTag("baud_115200_button"),
        ) {
          Text(
            text = "115200",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
          )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Button(
          onClick = onToggleConnection,
          shape = RoundedCornerShape(6.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = if (uiState.isConnected) IndustrialSurfaceVariant else PrecisionCyan,
              contentColor = if (uiState.isConnected) SafetyCrimsonBright else Color(0xFF061018),
            ),
          border = if (uiState.isConnected) BorderStroke(1.dp, SafetyCrimsonBright) else null,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
          modifier = Modifier.height(48.dp).testTag("usb_connect_button"),
        ) {
          Icon(
            imageVector = if (uiState.isConnected) Icons.Rounded.LinkOff else Icons.Rounded.Cable,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = if (uiState.isConnected) "DISC" else "LINK",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
          )
        }
      }

      // USB Device Dropdown + Refresh button
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ExposedDropdownMenuBox(
          expanded = dropdownExpanded,
          onExpandedChange = { dropdownExpanded = !dropdownExpanded },
          modifier = Modifier.weight(1f),
        ) {
          val selectedText =
            uiState.selectedDevice?.displayName
              ?: if (uiState.devices.isEmpty()) "No USB OTG device detected" else "Select USB serial device"

          OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            textStyle =
              MaterialTheme.typography.labelMedium.copy(
                color = if (uiState.selectedDevice != null) SteelWhite else SteelMuted,
              ),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = IndustrialTerminalWell,
                unfocusedContainerColor = IndustrialTerminalWell,
                focusedBorderColor = PrecisionCyan,
                unfocusedBorderColor = IndustrialOutline,
                focusedTextColor = SteelWhite,
                unfocusedTextColor = SteelWhite,
              ),
            modifier =
              Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                .testTag("usb_device_dropdown"),
          )

          ExposedDropdownMenu(
            expanded = dropdownExpanded,
            onDismissRequest = { dropdownExpanded = false },
            containerColor = IndustrialSurfaceVariant,
          ) {
            if (uiState.devices.isEmpty()) {
              DropdownMenuItem(
                text = {
                  Text(
                    text = "No USB serial devices (plug OTG & tap Refresh)",
                    style = MaterialTheme.typography.bodySmall,
                    color = SteelMuted,
                  )
                },
                onClick = {
                  dropdownExpanded = false
                  onRefreshDevices()
                },
              )
            } else {
              uiState.devices.forEach { item ->
                DropdownMenuItem(
                  text = {
                    Text(
                      text = item.displayName,
                      style = MaterialTheme.typography.labelMedium,
                      color = SteelWhite,
                    )
                  },
                  onClick = {
                    onSelectDevice(item)
                    dropdownExpanded = false
                  },
                )
              }
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(6.dp),
          color = IndustrialSurfaceVariant,
          border = BorderStroke(1.dp, IndustrialOutline),
        ) {
          IconButton(
            onClick = onRefreshDevices,
            modifier = Modifier.size(48.dp).testTag("refresh_usb_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = stringResource(R.string.cd_refresh_usb),
              tint = PrecisionCyan,
            )
          }
        }
      }
    }
  }
}

@Composable
fun JogControlDeck(
  selectedStepMm: Float,
  onSelectStep: (Float) -> Unit,
  onJog: (JogAxis, Boolean) -> Unit,
  onHome: () -> Unit,
  onUnlock: () -> Unit,
  onStatusQuery: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = IndustrialSurface,
    border = BorderStroke(1.dp, IndustrialOutline),
  ) {
    Column(
      modifier = Modifier.padding(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "JOG (MM)",
          style = MaterialTheme.typography.titleSmall,
          color = SteelMuted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          GrblProtocol.JOG_STEPS_MM.forEach { step ->
            val selected = selectedStepMm == step
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (selected) PrecisionCyanDark else IndustrialSurfaceVariant)
                  .border(
                    1.dp,
                    if (selected) PrecisionCyan else IndustrialOutline,
                    RoundedCornerShape(4.dp),
                  )
                  .clickable { onSelectStep(step) }
                  .padding(horizontal = 6.dp, vertical = 4.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = GrblProtocol.formatNumber(step),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                fontSize = 10.sp,
                color = if (selected) PrecisionCyan else SteelMuted,
              )
            }
          }
        }
      }

      // 3x3 Industrial Jog Matrix: Row 1 [Home, Y+, Z+] | Row 2 [X-, ?, X+] | Row 3 [$X, Y-, Z-]
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          JogKeyButton(
            label = "\$H",
            icon = Icons.Rounded.Home,
            accent = IndustrialAmber,
            onClick = onHome,
            testTag = "jog_home_button",
            modifier = Modifier.weight(1f),
          )
          JogKeyButton(
            label = "Y+",
            icon = Icons.Rounded.KeyboardArrowUp,
            accent = PrecisionCyan,
            onClick = { onJog(JogAxis.Y, true) },
            testTag = "jog_y_plus",
            modifier = Modifier.weight(1f),
          )
          JogKeyButton(
            label = "Z+",
            icon = Icons.Rounded.ArrowUpward,
            accent = SteelWhite,
            onClick = { onJog(JogAxis.Z, true) },
            testTag = "jog_z_plus",
            modifier = Modifier.weight(1f),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          JogKeyButton(
            label = "X-",
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            accent = PrecisionCyan,
            onClick = { onJog(JogAxis.X, false) },
            testTag = "jog_x_minus",
            modifier = Modifier.weight(1f),
          )
          JogKeyButton(
            label = "?",
            icon = null,
            accent = SteelMuted,
            onClick = onStatusQuery,
            testTag = "status_query_button",
            modifier = Modifier.weight(1f),
          )
          JogKeyButton(
            label = "X+",
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            accent = PrecisionCyan,
            onClick = { onJog(JogAxis.X, true) },
            testTag = "jog_x_plus",
            modifier = Modifier.weight(1f),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          JogKeyButton(
            label = "\$X",
            icon = null,
            accent = SteelMuted,
            onClick = onUnlock,
            testTag = "unlock_button",
            modifier = Modifier.weight(1f),
          )
          JogKeyButton(
            label = "Y-",
            icon = Icons.Rounded.KeyboardArrowDown,
            accent = PrecisionCyan,
            onClick = { onJog(JogAxis.Y, false) },
            testTag = "jog_y_minus",
            modifier = Modifier.weight(1f),
          )
          JogKeyButton(
            label = "Z-",
            icon = Icons.Rounded.ArrowDownward,
            accent = SteelWhite,
            onClick = { onJog(JogAxis.Z, false) },
            testTag = "jog_z_minus",
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun JogKeyButton(
  label: String,
  icon: ImageVector?,
  accent: Color,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier.height(48.dp).minimumInteractiveComponentSize().testTag(testTag),
    shape = RoundedCornerShape(6.dp),
    color = IndustrialSurfaceVariant,
    border = BorderStroke(1.dp, IndustrialOutline),
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = accent,
          modifier = Modifier.size(18.dp),
        )
      }
      Text(
        text = label,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (icon != null) 10.sp else 13.sp,
        color = accent,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun PenAndAbortDeck(
  penState: PenState,
  onPenUp: () -> Unit,
  onPenDown: () -> Unit,
  onAbort: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = IndustrialSurface,
    border = BorderStroke(1.dp, IndustrialOutline),
  ) {
    Column(
      modifier = Modifier.padding(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = "SERVO PEN & E-STOP",
        style = MaterialTheme.typography.titleSmall,
        color = SteelMuted,
        maxLines = 1,
      )

      // Pen Up -> M3 S0
      val isUp = penState == PenState.UP
      Surface(
        onClick = onPenUp,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pen_up_button"),
        shape = RoundedCornerShape(6.dp),
        color = if (isUp) SignalEmeraldDark else IndustrialSurfaceVariant,
        border = BorderStroke(1.dp, if (isUp) SignalEmerald else IndustrialOutline),
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.ArrowUpward,
              contentDescription = stringResource(R.string.cd_pen_up),
              tint = if (isUp) SignalEmerald else SteelWhite,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "PEN UP",
              style = MaterialTheme.typography.labelLarge,
              color = if (isUp) SignalEmerald else SteelWhite,
              maxLines = 1,
            )
          }
          Text(
            text = "M3 S0",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = if (isUp) SignalEmerald else SteelMuted,
          )
        }
      }

      // Pen Down -> M3 S1000
      val isDown = penState == PenState.DOWN
      Surface(
        onClick = onPenDown,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pen_down_button"),
        shape = RoundedCornerShape(6.dp),
        color = if (isDown) IndustrialAmberDark else IndustrialSurfaceVariant,
        border = BorderStroke(1.dp, if (isDown) IndustrialAmber else IndustrialOutline),
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.ArrowDownward,
              contentDescription = stringResource(R.string.cd_pen_down),
              tint = if (isDown) IndustrialAmber else SteelWhite,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "PEN DOWN",
              style = MaterialTheme.typography.labelLarge,
              color = if (isDown) IndustrialAmber else SteelWhite,
              maxLines = 1,
            )
          }
          Text(
            text = "M3 S1000",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = if (isDown) IndustrialAmber else SteelMuted,
          )
        }
      }

      // Large Red Emergency Stop / Abort Button -> sends Ctrl+X (\x18)
      Button(
        onClick = onAbort,
        shape = RoundedCornerShape(8.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = SafetyCrimson,
            contentColor = SteelWhite,
          ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("abort_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Warning,
          contentDescription = stringResource(R.string.cd_abort),
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.Start) {
          Text(
            text = "ABORT",
            style = MaterialTheme.typography.titleMedium,
            color = SteelWhite,
            maxLines = 1,
          )
          Text(
            text = "RESET (Ctrl+X)",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            color = SteelWhite.copy(alpha = 0.85f),
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
fun FileStreamingPanel(
  uiState: PlotterUiState,
  onPickFile: () -> Unit,
  onStartOrResume: () -> Unit,
  onPause: () -> Unit,
  onStop: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(10.dp),
    color = IndustrialSurface,
    border = BorderStroke(1.dp, IndustrialOutline),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onPickFile,
          shape = RoundedCornerShape(6.dp),
          border = BorderStroke(1.dp, IndustrialOutline),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor = IndustrialSurfaceVariant,
              contentColor = PrecisionCyan,
            ),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          modifier = Modifier.height(48.dp).testTag("pick_gcode_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.FolderOpen,
            contentDescription = stringResource(R.string.cd_pick_file),
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "FILE",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = uiState.loadedFileName ?: "Load .gcode or .nc file",
            style = MaterialTheme.typography.bodyMedium,
            color = if (uiState.loadedFileName != null) SteelWhite else SteelMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val pct = (uiState.streamProgress * 100).toInt()
          val statusText =
            if (uiState.totalFileLines > 0) {
              "${uiState.sentFileLines}/${uiState.totalFileLines} lines ($pct%) • ${uiState.streamState.name}"
            } else {
              "Ready to stream line-by-line"
            }
          Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            color =
              when (uiState.streamState) {
                StreamState.STREAMING -> PrecisionCyan
                StreamState.COMPLETED -> SignalEmerald
                StreamState.ABORTED,
                StreamState.ERROR -> SafetyCrimsonBright
                StreamState.PAUSED -> IndustrialAmber
                StreamState.IDLE -> SteelMuted
              },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (uiState.streamState == StreamState.STREAMING) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = IndustrialAmberDark,
            border = BorderStroke(1.dp, IndustrialAmber),
          ) {
            IconButton(
              onClick = onPause,
              modifier = Modifier.size(48.dp).testTag("stream_pause_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Pause,
                contentDescription = stringResource(R.string.cd_stream_pause),
                tint = IndustrialAmber,
              )
            }
          }
        } else {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color =
              if (uiState.totalFileLines > 0 && uiState.isConnected) SignalEmeraldDark
              else IndustrialSurfaceVariant,
            border =
              BorderStroke(
                1.dp,
                if (uiState.totalFileLines > 0 && uiState.isConnected) SignalEmerald
                else IndustrialOutline,
              ),
          ) {
            IconButton(
              onClick = onStartOrResume,
              modifier = Modifier.size(48.dp).testTag("stream_play_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.cd_stream_play),
                tint =
                  if (uiState.totalFileLines > 0 && uiState.isConnected) SignalEmerald
                  else SteelMuted,
              )
            }
          }
        }

        if (uiState.streamState == StreamState.STREAMING || uiState.streamState == StreamState.PAUSED) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = IndustrialSurfaceVariant,
            border = BorderStroke(1.dp, IndustrialOutline),
          ) {
            IconButton(
              onClick = onStop,
              modifier = Modifier.size(48.dp).testTag("stream_stop_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = stringResource(R.string.cd_stream_stop),
                tint = SafetyCrimsonBright,
              )
            }
          }
        }
      }

      LinearProgressIndicator(
        progress = { uiState.streamProgress },
        color =
          when (uiState.streamState) {
            StreamState.COMPLETED -> SignalEmerald
            StreamState.ABORTED,
            StreamState.ERROR -> SafetyCrimsonBright
            StreamState.PAUSED -> IndustrialAmber
            else -> PrecisionCyan
          },
        trackColor = IndustrialTerminalWell,
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
      )
    }
  }
}
