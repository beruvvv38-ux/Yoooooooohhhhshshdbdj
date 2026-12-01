package com.example.usb

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import com.example.grbl.GrblProtocol
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import java.io.IOException
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class UsbDeviceItem(
  val device: UsbDevice,
  val driverName: String,
  val displayName: String,
  val vendorId: Int,
  val productId: Int,
  val deviceId: Int,
)

enum class ConnectionState {
  DISCONNECTED,
  REQUESTING_PERMISSION,
  CONNECTING,
  CONNECTED,
  ERROR,
}

class UsbSerialController(context: Context) : SerialInputOutputManager.Listener {
  private val appContext = context.applicationContext
  private val usbManager = appContext.getSystemService(Context.USB_SERVICE) as? UsbManager

  private var usbSerialPort: UsbSerialPort? = null
  private var ioManager: SerialInputOutputManager? = null
  private val executor = Executors.newSingleThreadExecutor()
  private val lineBuffer = StringBuilder()
  private val bufferLock = Any()

  private var pendingDevice: UsbDeviceItem? = null
  private var currentBaudRate: Int = GrblProtocol.DEFAULT_BAUD_RATE

  private val _devices = MutableStateFlow<List<UsbDeviceItem>>(emptyList())
  val devices: StateFlow<List<UsbDeviceItem>> = _devices.asStateFlow()

  private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
  val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

  private val _connectedDevice = MutableStateFlow<UsbDeviceItem?>(null)
  val connectedDevice: StateFlow<UsbDeviceItem?> = _connectedDevice.asStateFlow()

  private val _incomingLines = MutableSharedFlow<String>(extraBufferCapacity = 256)
  val incomingLines: SharedFlow<String> = _incomingLines.asSharedFlow()

  private val _systemEvents = MutableSharedFlow<String>(extraBufferCapacity = 64)
  val systemEvents: SharedFlow<String> = _systemEvents.asSharedFlow()

  private val usbReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
          ACTION_USB_PERMISSION -> {
            val device = extractUsbDevice(intent)
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            if (granted && device != null) {
              val item =
                pendingDevice?.takeIf { it.device.deviceId == device.deviceId }
                  ?: refreshDevices().firstOrNull { it.device.deviceId == device.deviceId }
              pendingDevice = null
              if (item != null) {
                openDeviceConnection(item, currentBaudRate)
              } else {
                _connectionState.value = ConnectionState.ERROR
                emitSystemEvent("USB permission granted, but serial driver was not found.")
              }
            } else {
              pendingDevice = null
              _connectionState.value = ConnectionState.DISCONNECTED
              emitSystemEvent("USB permission denied by user.")
            }
          }

          UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
            refreshDevices()
            emitSystemEvent("USB OTG device attached.")
          }

          UsbManager.ACTION_USB_DEVICE_DETACHED -> {
            val detached = extractUsbDevice(intent)
            refreshDevices()
            if (detached != null && _connectedDevice.value?.deviceId == detached.deviceId) {
              emitSystemEvent("USB device detached. Closing port.")
              disconnect()
            }
          }
        }
      }
    }

  init {
    val permissionFilter = IntentFilter(ACTION_USB_PERMISSION)
    val usbHardwareFilter =
      IntentFilter().apply {
        addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
        addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
      }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      appContext.registerReceiver(usbReceiver, permissionFilter, Context.RECEIVER_NOT_EXPORTED)
      appContext.registerReceiver(usbReceiver, usbHardwareFilter, Context.RECEIVER_EXPORTED)
    } else {
      @Suppress("UnspecifiedRegisterReceiverFlag")
      appContext.registerReceiver(usbReceiver, permissionFilter)
      @Suppress("UnspecifiedRegisterReceiverFlag")
      appContext.registerReceiver(usbReceiver, usbHardwareFilter)
    }

    refreshDevices()
  }

  fun refreshDevices(): List<UsbDeviceItem> {
    val manager = usbManager ?: return emptyList()
    val drivers: List<UsbSerialDriver> = UsbSerialProber.getDefaultProber().findAllDrivers(manager)
    val items =
      drivers.map { driver ->
        val device = driver.device
        val driverShort = driver.javaClass.simpleName.removeSuffix("SerialDriver")
        val product = device.productName?.takeIf { it.isNotBlank() } ?: "USB Serial"
        val vidHex = "%04X".format(device.vendorId)
        val pidHex = "%04X".format(device.productId)
        UsbDeviceItem(
          device = device,
          driverName = driverShort,
          displayName = "$product [$driverShort • $vidHex:$pidHex]",
          vendorId = device.vendorId,
          productId = device.productId,
          deviceId = device.deviceId,
        )
      }
    _devices.value = items
    return items
  }

  fun connect(deviceItem: UsbDeviceItem, baudRate: Int) {
    val manager = usbManager
    if (manager == null) {
      _connectionState.value = ConnectionState.ERROR
      emitSystemEvent("USB Host service unavailable on this device.")
      return
    }

    currentBaudRate = baudRate
    disconnect(silent = true)

    if (!manager.hasPermission(deviceItem.device)) {
      pendingDevice = deviceItem
      _connectionState.value = ConnectionState.REQUESTING_PERMISSION
      val explicitIntent = Intent(ACTION_USB_PERMISSION).apply { setPackage(appContext.packageName) }
      val flags =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
          PendingIntent.FLAG_UPDATE_CURRENT
        }
      val permissionIntent = PendingIntent.getBroadcast(appContext, 0, explicitIntent, flags)
      emitSystemEvent("Requesting USB permission for ${deviceItem.displayName}...")
      manager.requestPermission(deviceItem.device, permissionIntent)
      return
    }

    openDeviceConnection(deviceItem, baudRate)
  }

  private fun openDeviceConnection(deviceItem: UsbDeviceItem, baudRate: Int) {
    val manager = usbManager ?: return
    _connectionState.value = ConnectionState.CONNECTING

    val driver =
      UsbSerialProber.getDefaultProber().findAllDrivers(manager).firstOrNull {
        it.device.deviceId == deviceItem.deviceId
      }

    if (driver == null || driver.ports.isEmpty()) {
      _connectionState.value = ConnectionState.ERROR
      emitSystemEvent("No compatible serial port found for ${deviceItem.displayName}.")
      return
    }

    try {
      val connection = manager.openDevice(driver.device)
      if (connection == null) {
        _connectionState.value = ConnectionState.ERROR
        emitSystemEvent("Failed to open USB connection.")
        return
      }

      val port = driver.ports[0]
      port.open(connection)
      port.setParameters(
        baudRate,
        8,
        UsbSerialPort.STOPBITS_1,
        UsbSerialPort.PARITY_NONE,
      )
      try {
        port.dtr = true
        port.rts = true
      } catch (_: Exception) {
        // Some USB-to-serial adapters do not support DTR/RTS lines.
      }

      usbSerialPort = port
      synchronized(bufferLock) { lineBuffer.clear() }
      ioManager = SerialInputOutputManager(port, this)
      executor.submit(ioManager)

      _connectedDevice.value = deviceItem
      _connectionState.value = ConnectionState.CONNECTED
      emitSystemEvent("Connected to ${deviceItem.displayName} @ $baudRate baud.")
    } catch (e: Exception) {
      _connectionState.value = ConnectionState.ERROR
      emitSystemEvent("Connection error: ${e.message ?: "Unknown IO error"}")
      disconnect(silent = true)
    }
  }

  fun applyBaudRate(baudRate: Int): Boolean {
    currentBaudRate = baudRate
    val port = usbSerialPort ?: return false
    return try {
      port.setParameters(
        baudRate,
        8,
        UsbSerialPort.STOPBITS_1,
        UsbSerialPort.PARITY_NONE,
      )
      emitSystemEvent("Port baud rate updated to $baudRate.")
      true
    } catch (e: IOException) {
      emitSystemEvent("Failed to set baud rate $baudRate: ${e.message}")
      false
    }
  }

  fun writeLine(command: String): Boolean {
    val port = usbSerialPort ?: return false
    return try {
      val bytes = "$command\n".toByteArray(Charsets.US_ASCII)
      port.write(bytes, WRITE_TIMEOUT_MS)
      true
    } catch (e: IOException) {
      emitSystemEvent("Serial write error: ${e.message}")
      false
    }
  }

  fun writeRawByte(byte: Byte): Boolean {
    val port = usbSerialPort ?: return false
    return try {
      port.write(byteArrayOf(byte), WRITE_TIMEOUT_MS)
      true
    } catch (e: IOException) {
      emitSystemEvent("Serial raw write error: ${e.message}")
      false
    }
  }

  fun disconnect(silent: Boolean = false) {
    val wasConnected = usbSerialPort != null
    try {
      ioManager?.listener = null
      ioManager?.stop()
    } catch (_: Exception) {
    } finally {
      ioManager = null
    }

    try {
      usbSerialPort?.close()
    } catch (_: IOException) {
    } finally {
      usbSerialPort = null
    }

    _connectedDevice.value = null
    if (!silent || wasConnected) {
      _connectionState.value = ConnectionState.DISCONNECTED
    }
    if (!silent && wasConnected) {
      emitSystemEvent("Serial port disconnected.")
    }
  }

  override fun onNewData(data: ByteArray?) {
    if (data == null || data.isEmpty()) return
    val text = String(data, Charsets.US_ASCII)
    val completedLines = mutableListOf<String>()

    synchronized(bufferLock) {
      for (ch in text) {
        if (ch == '\n' || ch == '\r') {
          if (lineBuffer.isNotEmpty()) {
            completedLines.add(lineBuffer.toString())
            lineBuffer.clear()
          }
        } else {
          lineBuffer.append(ch)
        }
      }
    }

    for (line in completedLines) {
      _incomingLines.tryEmit(line)
    }
  }

  override fun onRunError(e: Exception?) {
    emitSystemEvent("Serial runner stopped: ${e?.message ?: "Connection lost"}")
    disconnect()
  }

  fun release() {
    disconnect(silent = true)
    try {
      appContext.unregisterReceiver(usbReceiver)
    } catch (_: IllegalArgumentException) {
    }
    executor.shutdownNow()
  }

  private fun emitSystemEvent(message: String) {
    _systemEvents.tryEmit(message)
  }

  private fun extractUsbDevice(intent: Intent): UsbDevice? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
    } else {
      @Suppress("DEPRECATION")
      intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
    }
  }

  companion object {
    private const val ACTION_USB_PERMISSION = "com.aistudio.grblplotter.k7m2px.USB_PERMISSION"
    private const val WRITE_TIMEOUT_MS = 2000
  }
}
