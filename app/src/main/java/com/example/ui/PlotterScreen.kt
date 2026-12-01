package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.PlotterUiState
import com.example.R
import com.example.grbl.GrblProtocol
import com.example.grbl.JogAxis
import com.example.grbl.TerminalEntry
import com.example.grbl.TerminalLineType
import com.example.ui.theme.IndustrialAmber
import com.example.ui.theme.IndustrialBackground
import com.example.ui.theme.IndustrialOutline
import com.example.ui.theme.IndustrialSurface
import com.example.ui.theme.IndustrialSurfaceVariant
import com.example.ui.theme.IndustrialTerminalWell
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrecisionCyan
import com.example.ui.theme.SafetyCrimsonBright
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SteelDim
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.SteelWhite
import com.example.usb.UsbDeviceItem

@Composable
fun PlotterScreen(
  uiState: PlotterUiState,
  onSelectDevice: (UsbDeviceItem) -> Unit,
  onRefreshDevices: () -> Unit,
  onSetBaud115200: () -> Unit,
  onToggleConnection: () -> Unit,
  onSelectJogStep: (Float) -> Unit,
  onJog: (JogAxis, Boolean) -> Unit,
  onHome: () -> Unit,
  onQuickCommand: (String) -> Unit,
  onPenUp: () -> Unit,
  onPenDown: () -> Unit,
  onAbort: () -> Unit,
  onPickFile: () -> Unit,
  onStartOrResumeStream: () -> Unit,
  onPauseStream: () -> Unit,
  onStopStream: () -> Unit,
  onCommandInputChange: (String) -> Unit,
  onSendManualCommand: () -> Unit,
  onClearTerminal: () -> Unit,
) {
  Scaffold(
    containerColor = IndustrialBackground,
    contentWindowInsets = WindowInsets.safeDrawing,
  ) { innerPadding ->
    BoxWithConstraints(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .imePadding()
          .padding(8.dp),
    ) {
      val isWide = maxWidth >= 640.dp
      val isVeryShortPortrait = !isWide && maxHeight < 640.dp

      if (isWide) {
        // Landscape / Tablet: Dual-column industrial console
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(
            modifier =
              Modifier
                .weight(0.52f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            UsbConnectionPanel(
              uiState = uiState,
              onSelectDevice = onSelectDevice,
              onRefreshDevices = onRefreshDevices,
              onSetBaud115200 = onSetBaud115200,
              onToggleConnection = onToggleConnection,
            )

            Row(
              modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              JogControlDeck(
                selectedStepMm = uiState.jogStepMm,
                onSelectStep = onSelectJogStep,
                onJog = onJog,
                onHome = onHome,
                onUnlock = { onQuickCommand(GrblProtocol.UNLOCK_COMMAND) },
                onStatusQuery = { onQuickCommand(GrblProtocol.STATUS_QUERY_COMMAND) },
                modifier = Modifier.weight(0.54f).fillMaxHeight(),
              )

              PenAndAbortDeck(
                penState = uiState.penState,
                onPenUp = onPenUp,
                onPenDown = onPenDown,
                onAbort = onAbort,
                modifier = Modifier.weight(0.46f).fillMaxHeight(),
              )
            }

            FileStreamingPanel(
              uiState = uiState,
              onPickFile = onPickFile,
              onStartOrResume = onStartOrResumeStream,
              onPause = onPauseStream,
              onStop = onStopStream,
            )
          }

          TerminalConsolePanel(
            entries = uiState.terminalEntries,
            commandInput = uiState.commandInput,
            onCommandInputChange = onCommandInputChange,
            onSendCommand = onSendManualCommand,
            onQuickCommand = onQuickCommand,
            onClear = onClearTerminal,
            modifier = Modifier.weight(0.48f).fillMaxHeight(),
          )
        }
      } else {
        // Portrait Phone: Single-screen industrial layout without scrolling on standard phones
        val columnModifier =
          if (isVeryShortPortrait) {
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
          } else {
            Modifier.fillMaxSize()
          }

        Column(
          modifier = columnModifier,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          UsbConnectionPanel(
            uiState = uiState,
            onSelectDevice = onSelectDevice,
            onRefreshDevices = onRefreshDevices,
            onSetBaud115200 = onSetBaud115200,
            onToggleConnection = onToggleConnection,
          )

          Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            JogControlDeck(
              selectedStepMm = uiState.jogStepMm,
              onSelectStep = onSelectJogStep,
              onJog = onJog,
              onHome = onHome,
              onUnlock = { onQuickCommand(GrblProtocol.UNLOCK_COMMAND) },
              onStatusQuery = { onQuickCommand(GrblProtocol.STATUS_QUERY_COMMAND) },
              modifier = Modifier.weight(0.54f).fillMaxHeight(),
            )

            PenAndAbortDeck(
              penState = uiState.penState,
              onPenUp = onPenUp,
              onPenDown = onPenDown,
              onAbort = onAbort,
              modifier = Modifier.weight(0.46f).fillMaxHeight(),
            )
          }

          FileStreamingPanel(
            uiState = uiState,
            onPickFile = onPickFile,
            onStartOrResume = onStartOrResumeStream,
            onPause = onPauseStream,
            onStop = onStopStream,
          )

          TerminalConsolePanel(
            entries = uiState.terminalEntries,
            commandInput = uiState.commandInput,
            onCommandInputChange = onCommandInputChange,
            onSendCommand = onSendManualCommand,
            onQuickCommand = onQuickCommand,
            onClear = onClearTerminal,
            modifier =
              if (isVeryShortPortrait) {
                Modifier.fillMaxWidth().height(220.dp)
              } else {
                Modifier.fillMaxWidth().weight(1f).heightIn(min = 160.dp)
              },
          )
        }
      }
    }
  }
}

@Composable
fun TerminalConsolePanel(
  entries: List<TerminalEntry>,
  commandInput: String,
  onCommandInputChange: (String) -> Unit,
  onSendCommand: () -> Unit,
  onQuickCommand: (String) -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()

  LaunchedEffect(entries.size) {
    if (entries.isNotEmpty()) {
      listState.animateScrollToItem(entries.lastIndex)
    }
  }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = IndustrialSurface,
    border = BorderStroke(1.dp, IndustrialOutline),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Console Toolbar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "SERIAL CONSOLE",
          style = MaterialTheme.typography.titleSmall,
          color = SteelMuted,
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          QuickCommandChip("$$") { onQuickCommand(GrblProtocol.SETTINGS_COMMAND) }
          QuickCommandChip("\$X") { onQuickCommand(GrblProtocol.UNLOCK_COMMAND) }
          QuickCommandChip("?") { onQuickCommand(GrblProtocol.STATUS_QUERY_COMMAND) }

          IconButton(
            onClick = onClear,
            modifier = Modifier.size(48.dp).testTag("clear_console_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteSweep,
              contentDescription = stringResource(R.string.cd_clear_console),
              tint = SteelMuted,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      HorizontalDivider(color = IndustrialOutline, thickness = 1.dp)

      // Recessed Terminal Log Area
      Box(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .background(IndustrialTerminalWell)
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        if (entries.isEmpty()) {
          Text(
            text = "Terminal cleared. Enter G-code below (e.g. $$, G0 X10 Y10).",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = SteelDim,
            modifier = Modifier.align(Alignment.TopStart),
          )
        } else {
          LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("terminal_log_list"),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            items(entries, key = { it.id }) { entry ->
              val lineColor =
                when (entry.type) {
                  TerminalLineType.TX -> PrecisionCyan
                  TerminalLineType.OK -> SignalEmerald
                  TerminalLineType.ERROR,
                  TerminalLineType.ALARM -> SafetyCrimsonBright
                  TerminalLineType.SYSTEM -> IndustrialAmber
                  TerminalLineType.RX -> SteelWhite
                }
              Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                  text = "[${entry.timestamp}] ",
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 10.sp,
                  color = SteelDim,
                )
                Text(
                  text = entry.text,
                  fontFamily = JetBrainsMonoFontFamily,
                  fontWeight =
                    if (entry.type == TerminalLineType.ALARM || entry.type == TerminalLineType.TX) {
                      FontWeight.Medium
                    } else {
                      FontWeight.Normal
                    },
                  fontSize = 11.sp,
                  lineHeight = 15.sp,
                  color = lineColor,
                )
              }
            }
          }
        }
      }

      HorizontalDivider(color = IndustrialOutline, thickness = 1.dp)

      // G-code Input + Send Bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        OutlinedTextField(
          value = commandInput,
          onValueChange = onCommandInputChange,
          singleLine = true,
          placeholder = {
            Text(
              text = "G-code (e.g. $$, G0 X10 Y10)",
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 12.sp,
              color = SteelDim,
            )
          },
          textStyle =
            MaterialTheme.typography.bodySmall.copy(
              fontSize = 13.sp,
              color = SteelWhite,
            ),
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.Characters,
              imeAction = ImeAction.Send,
            ),
          keyboardActions = KeyboardActions(onSend = { onSendCommand() }),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = IndustrialTerminalWell,
              unfocusedContainerColor = IndustrialTerminalWell,
              focusedBorderColor = PrecisionCyan,
              unfocusedBorderColor = IndustrialOutline,
              cursorColor = PrecisionCyan,
            ),
          modifier = Modifier.weight(1f).testTag("gcode_input_field"),
        )

        Button(
          onClick = onSendCommand,
          shape = RoundedCornerShape(6.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = PrecisionCyan,
              contentColor = Color(0xFF061018),
            ),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
          modifier = Modifier.height(52.dp).testTag("send_gcode_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Send,
            contentDescription = stringResource(R.string.cd_send_command),
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun QuickCommandChip(label: String, onClick: () -> Unit) {
  Box(
    modifier =
      Modifier
        .clip(RoundedCornerShape(4.dp))
        .background(IndustrialSurfaceVariant)
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    Text(
      text = label,
      fontFamily = JetBrainsMonoFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 11.sp,
      color = PrecisionCyan,
    )
  }
}
