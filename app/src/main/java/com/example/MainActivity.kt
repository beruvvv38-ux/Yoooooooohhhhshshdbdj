package com.example

import android.content.Intent
import android.graphics.Color
import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.PlotterScreen
import com.example.ui.theme.GrblPlotterTheme

class MainActivity : ComponentActivity() {
  private val viewModel: PlotterViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )

    if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
      viewModel.refreshUsbDevices()
    }

    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      val filePickerLauncher =
        rememberLauncherForActivityResult(
          contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
          if (uri != null) {
            viewModel.loadGcodeFile(uri)
          }
        }

      GrblPlotterTheme {
        PlotterScreen(
          uiState = uiState,
          onSelectDevice = viewModel::selectDevice,
          onRefreshDevices = viewModel::refreshUsbDevices,
          onSetBaud115200 = viewModel::setBaudRate115200,
          onToggleConnection = viewModel::toggleConnection,
          onSelectJogStep = viewModel::selectJogStep,
          onJog = viewModel::jog,
          onHome = viewModel::homePlotter,
          onQuickCommand = viewModel::sendQuickCommand,
          onPenUp = viewModel::penUp,
          onPenDown = viewModel::penDown,
          onAbort = viewModel::emergencyAbort,
          onPickFile = { filePickerLauncher.launch(arrayOf("*/*")) },
          onStartOrResumeStream = viewModel::startOrResumeStreaming,
          onPauseStream = viewModel::pauseStreaming,
          onStopStream = viewModel::stopStreaming,
          onCommandInputChange = viewModel::onCommandInputChange,
          onSendManualCommand = viewModel::sendManualCommand,
          onClearTerminal = viewModel::clearTerminal,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
      viewModel.refreshUsbDevices()
    }
  }
}
