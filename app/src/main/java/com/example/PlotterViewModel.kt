package com.example

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.grbl.GrblProtocol
import com.example.grbl.GrblStatus
import com.example.grbl.JogAxis
import com.example.grbl.PenState
import com.example.grbl.StreamState
import com.example.grbl.TerminalEntry
import com.example.grbl.TerminalLineType
import com.example.usb.ConnectionState
import com.example.usb.UsbDeviceItem
import com.example.usb.UsbSerialController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlotterUiState(
  val devices: List<UsbDeviceItem> = emptyList(),
  val selectedDevice: UsbDeviceItem? = null,
  val baudRate: Int = GrblProtocol.DEFAULT_BAUD_RATE,
  val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
  val grblStatus: GrblStatus = GrblStatus(state = "Offline"),
  val penState: PenState = PenState.UNKNOWN,
  val jogStepMm: Float = 10f,
  val jogFeedRate: Int = 1200,
  val loadedFileName: String? = null,
  val totalFileLines: Int = 0,
  val sentFileLines: Int = 0,
  val streamState: StreamState = StreamState.IDLE,
  val commandInput: String = "",
  val terminalEntries: List<TerminalEntry> = emptyList(),
) {
  val isConnected: Boolean
    get() = connectionState == ConnectionState.CONNECTED

  val streamProgress: Float
    get() = if (totalFileLines > 0) sentFileLines.toFloat() / totalFileLines.toFloat() else 0f
}

class PlotterViewModel(application: Application) : AndroidViewModel(application) {
  private val usbController = UsbSerialController(application)

  private val _uiState = MutableStateFlow(PlotterUiState())
  val uiState: StateFlow<PlotterUiState> = _uiState.asStateFlow()

  private var loadedCommands: List<String> = emptyList()
  private var streamJob: Job? = null
  private var pendingAck: CompletableDeferred<Boolean>? = null
  private var nextEntryId = 1L
  private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.US)

  init {
    appendTerminal("GRBL Plotter ready. Connect USB OTG board @ 115200 baud.", TerminalLineType.SYSTEM)

    viewModelScope.launch {
      usbController.devices.collect { deviceList ->
        _uiState.update { current ->
          val nextSelected =
            deviceList.firstOrNull { it.deviceId == current.selectedDevice?.deviceId }
              ?: deviceList.firstOrNull()
          current.copy(devices = deviceList, selectedDevice = nextSelected)
        }
      }
    }

    viewModelScope.launch {
      usbController.connectionState.collect { state ->
        _uiState.update { current ->
          val nextGrbl =
            if (state == ConnectionState.CONNECTED) {
              GrblStatus(state = "Connected")
            } else {
              GrblStatus(state = "Offline")
            }
          current.copy(
            connectionState = state,
            grblStatus = if (state == ConnectionState.CONNECTED && current.grblStatus.state != "Offline") {
              current.grblStatus
            } else {
              nextGrbl
            },
          )
        }
        if (state == ConnectionState.DISCONNECTED || state == ConnectionState.ERROR) {
          cancelPendingStreaming(StreamState.ABORTED, silent = true)
        }
      }
    }

    viewModelScope.launch {
      usbController.systemEvents.collect { event ->
        appendTerminal(event, TerminalLineType.SYSTEM)
      }
    }

    viewModelScope.launch {
      usbController.incomingLines.collect { line ->
        handleIncomingSerialLine(line)
      }
    }
  }

  fun refreshUsbDevices() {
    val found = usbController.refreshDevices()
    if (found.isEmpty()) {
      appendTerminal("USB scan complete: no compatible serial devices found.", TerminalLineType.SYSTEM)
    } else {
      appendTerminal("USB scan found ${found.size} device(s).", TerminalLineType.SYSTEM)
    }
  }

  fun selectDevice(device: UsbDeviceItem) {
    _uiState.update { it.copy(selectedDevice = device) }
  }

  fun setBaudRate115200() {
    val baud = GrblProtocol.DEFAULT_BAUD_RATE
    _uiState.update { it.copy(baudRate = baud) }
    if (_uiState.value.isConnected) {
      usbController.applyBaudRate(baud)
    } else {
      appendTerminal("Baud rate set to $baud.", TerminalLineType.SYSTEM)
    }
  }

  fun toggleConnection() {
    val state = _uiState.value
    if (state.isConnected) {
      cancelPendingStreaming(StreamState.IDLE, silent = true)
      usbController.disconnect()
      return
    }
    val target = state.selectedDevice ?: state.devices.firstOrNull()
    if (target == null) {
      refreshUsbDevices()
      appendTerminal("No USB OTG serial device selected.", TerminalLineType.ERROR)
      return
    }
    usbController.connect(target, state.baudRate)
  }

  fun onCommandInputChange(value: String) {
    _uiState.update { it.copy(commandInput = value) }
  }

  fun sendManualCommand() {
    val cmd = _uiState.value.commandInput.trim()
    if (cmd.isEmpty()) return
    if (sendCommand(cmd)) {
      _uiState.update { it.copy(commandInput = "") }
    }
  }

  fun sendQuickCommand(command: String) {
    sendCommand(command)
  }

  fun selectJogStep(stepMm: Float) {
    _uiState.update { it.copy(jogStepMm = stepMm) }
  }

  fun jog(axis: JogAxis, positive: Boolean) {
    val state = _uiState.value
    val cmd = GrblProtocol.buildJogCommand(axis, positive, state.jogStepMm, state.jogFeedRate)
    sendCommand(cmd)
  }

  fun homePlotter() {
    sendCommand(GrblProtocol.HOME_COMMAND)
  }

  fun penUp() {
    if (sendCommand(GrblProtocol.PEN_UP_COMMAND)) {
      _uiState.update { it.copy(penState = PenState.UP) }
    }
  }

  fun penDown() {
    if (sendCommand(GrblProtocol.PEN_DOWN_COMMAND)) {
      _uiState.update { it.copy(penState = PenState.DOWN) }
    }
  }

  /**
   * Emergency Stop: immediately cancels any active file stream and sends Ctrl+X (\x18) soft reset.
   */
  fun emergencyAbort() {
    cancelPendingStreaming(StreamState.ABORTED, silent = false)
    val sent = usbController.writeRawByte(GrblProtocol.SOFT_RESET_BYTE)
    if (sent) {
      appendTerminal("> [CTRL+X / 0x18] EMERGENCY ABORT", TerminalLineType.ALARM)
    } else {
      appendTerminal("ABORT pressed (no active USB connection; local stream halted).", TerminalLineType.ALARM)
    }
  }

  fun loadGcodeFile(uri: Uri) {
    viewModelScope.launch {
      val contentResolver = getApplication<Application>().contentResolver
      val result =
        withContext(Dispatchers.IO) {
          val name = resolveFileName(contentResolver, uri) ?: "job.gcode"
          val rawText =
            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
              ?: return@withContext null
          val parsedLines = GrblProtocol.parseGcodeLines(rawText)
          Triple(name, parsedLines, rawText.lines().size)
        }

      if (result == null) {
        appendTerminal("Failed to read selected G-code file.", TerminalLineType.ERROR)
        return@launch
      }

      val (fileName, executableLines, rawLineCount) = result
      cancelPendingStreaming(StreamState.IDLE, silent = true)
      loadedCommands = executableLines
      _uiState.update {
        it.copy(
          loadedFileName = fileName,
          totalFileLines = executableLines.size,
          sentFileLines = 0,
          streamState = StreamState.IDLE,
        )
      }
      appendTerminal(
        "Loaded '$fileName': ${executableLines.size} executable lines ($rawLineCount raw lines).",
        TerminalLineType.SYSTEM,
      )
    }
  }

  fun startOrResumeStreaming() {
    val state = _uiState.value
    if (!state.isConnected) {
      appendTerminal("Connect to a GRBL board before streaming a file.", TerminalLineType.ERROR)
      return
    }
    if (loadedCommands.isEmpty()) {
      appendTerminal("Load a .gcode or .nc file first.", TerminalLineType.ERROR)
      return
    }
    if (state.streamState == StreamState.STREAMING) return

    val startIndex =
      when (state.streamState) {
        StreamState.PAUSED -> state.sentFileLines
        else -> {
          _uiState.update { it.copy(sentFileLines = 0) }
          0
        }
      }

    _uiState.update { it.copy(streamState = StreamState.STREAMING) }
    appendTerminal(
      if (startIndex == 0) "Starting file stream (${loadedCommands.size} lines)..."
      else "Resuming file stream from line ${startIndex + 1}...",
      TerminalLineType.SYSTEM,
    )

    streamJob =
      viewModelScope.launch {
        try {
          for (index in startIndex until loadedCommands.size) {
            if (_uiState.value.streamState != StreamState.STREAMING) break
            val line = loadedCommands[index]

            val ack = CompletableDeferred<Boolean>()
            pendingAck = ack

            val written = usbController.writeLine(line)
            if (!written) {
              pendingAck = null
              _uiState.update { it.copy(streamState = StreamState.ERROR) }
              appendTerminal("Stream stopped: failed writing line ${index + 1}.", TerminalLineType.ERROR)
              return@launch
            }

            appendTerminal("> $line", TerminalLineType.TX)
            val ok = ack.await()
            pendingAck = null

            if (!ok) {
              _uiState.update { it.copy(streamState = StreamState.ERROR) }
              appendTerminal("Stream halted on GRBL error/alarm at line ${index + 1}.", TerminalLineType.ERROR)
              return@launch
            }

            _uiState.update { it.copy(sentFileLines = index + 1) }
          }

          if (_uiState.value.streamState == StreamState.STREAMING) {
            _uiState.update { it.copy(streamState = StreamState.COMPLETED) }
            appendTerminal("File streaming complete (${loadedCommands.size} lines sent).", TerminalLineType.SYSTEM)
          }
        } catch (_: kotlinx.coroutines.CancellationException) {
          // Handled by pause or abort
        } finally {
          pendingAck = null
        }
      }
  }

  fun pauseStreaming() {
    if (_uiState.value.streamState != StreamState.STREAMING) return
    _uiState.update { it.copy(streamState = StreamState.PAUSED) }
    pendingAck?.cancel()
    streamJob?.cancel()
    streamJob = null
    appendTerminal("File stream paused at line ${_uiState.value.sentFileLines}/${loadedCommands.size}.", TerminalLineType.SYSTEM)
  }

  fun stopStreaming() {
    cancelPendingStreaming(StreamState.IDLE, silent = false)
    _uiState.update { it.copy(sentFileLines = 0) }
  }

  fun clearTerminal() {
    _uiState.update { it.copy(terminalEntries = emptyList()) }
  }

  private fun cancelPendingStreaming(targetState: StreamState, silent: Boolean) {
    val wasActive =
      _uiState.value.streamState == StreamState.STREAMING ||
        _uiState.value.streamState == StreamState.PAUSED
    pendingAck?.cancel()
    pendingAck = null
    streamJob?.cancel()
    streamJob = null
    _uiState.update { it.copy(streamState = targetState) }
    if (!silent && wasActive) {
      appendTerminal("File streaming stopped ($targetState).", TerminalLineType.SYSTEM)
    }
  }

  private fun sendCommand(command: String): Boolean {
    if (!_uiState.value.isConnected) {
      appendTerminal("Not connected. Cannot send: $command", TerminalLineType.ERROR)
      return false
    }
    val sent = usbController.writeLine(command)
    if (sent) {
      appendTerminal("> $command", TerminalLineType.TX)
    }
    return sent
  }

  private fun handleIncomingSerialLine(rawLine: String) {
    val trimmed = rawLine.trim()
    if (trimmed.isEmpty()) return

    val status = GrblProtocol.parseStatusReport(trimmed)
    if (status != null) {
      _uiState.update { it.copy(grblStatus = status) }
    }

    val type = GrblProtocol.classifyRxLine(trimmed)
    appendTerminal("< $trimmed", type)

    when (type) {
      TerminalLineType.OK -> pendingAck?.complete(true)
      TerminalLineType.ERROR,
      TerminalLineType.ALARM -> pendingAck?.complete(false)
      else -> Unit
    }
  }

  private fun appendTerminal(message: String, type: TerminalLineType) {
    val timestamp = timeFormatter.format(Date())
    val entry =
      TerminalEntry(
        id = nextEntryId++,
        timestamp = timestamp,
        text = message,
        type = type,
      )
    _uiState.update { state ->
      val updated = (state.terminalEntries + entry).takeLast(MAX_TERMINAL_LINES)
      state.copy(terminalEntries = updated)
    }
  }

  private fun resolveFileName(contentResolver: ContentResolver, uri: Uri): String? {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0) return cursor.getString(index)
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/')
  }

  override fun onCleared() {
    cancelPendingStreaming(StreamState.IDLE, silent = true)
    usbController.release()
    super.onCleared()
  }

  companion object {
    private const val MAX_TERMINAL_LINES = 300
  }
}
