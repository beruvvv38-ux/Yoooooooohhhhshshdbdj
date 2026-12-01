package com.example.grbl

import java.util.Locale

enum class JogAxis(val symbol: String) {
  X("X"),
  Y("Y"),
  Z("Z"),
}

enum class PenState {
  UNKNOWN,
  UP,
  DOWN,
}

enum class StreamState {
  IDLE,
  STREAMING,
  PAUSED,
  COMPLETED,
  ABORTED,
  ERROR,
}

enum class TerminalLineType {
  TX,
  RX,
  OK,
  ERROR,
  ALARM,
  SYSTEM,
}

data class TerminalEntry(
  val id: Long,
  val timestamp: String,
  val text: String,
  val type: TerminalLineType,
)

data class GrblStatus(
  val state: String,
  val x: Float? = null,
  val y: Float? = null,
  val z: Float? = null,
)

object GrblProtocol {
  const val DEFAULT_BAUD_RATE = 115200
  const val PEN_UP_COMMAND = "M3 S0"
  const val PEN_DOWN_COMMAND = "M3 S1000"
  const val HOME_COMMAND = "\$H"
  const val UNLOCK_COMMAND = "\$X"
  const val STATUS_QUERY_COMMAND = "?"
  const val SETTINGS_COMMAND = "$$"
  const val SOFT_RESET_BYTE: Byte = 0x18 // Ctrl+X (\x18)

  val JOG_STEPS_MM = listOf(0.1f, 1f, 10f, 50f)

  /**
   * Formats a GRBL v1.1 relative jog command: e.g. `$J=G91 G21 X10 F1000`.
   */
  fun buildJogCommand(
    axis: JogAxis,
    positive: Boolean,
    stepMm: Float,
    feedRate: Int = 1200,
  ): String {
    val signedStep = if (positive) stepMm else -stepMm
    val stepFormatted = formatNumber(signedStep)
    return "\$J=G91 G21 ${axis.symbol}$stepFormatted F$feedRate"
  }

  /**
   * Strips G-code comments (`(...)` and `;...`), program delimiters (`%`), and whitespace.
   * Returns `null` if the line has no executable command.
   */
  fun sanitizeGcodeLine(rawLine: String): String? {
    var cleaned = rawLine.trim()
    if (cleaned.isEmpty()) return null

    // Strip inline semicolon comments
    val semiIndex = cleaned.indexOf(';')
    if (semiIndex >= 0) {
      cleaned = cleaned.substring(0, semiIndex)
    }

    // Strip parenthetical comments (...)
    cleaned = cleaned.replace(Regex("\\([^)]*\\)"), "").trim()

    if (cleaned.isEmpty() || cleaned == "%") return null
    return cleaned
  }

  fun parseGcodeLines(content: String): List<String> {
    return content.lineSequence().mapNotNull { sanitizeGcodeLine(it) }.toList()
  }

  /**
   * Parses GRBL real-time status response such as `<Idle|MPos:0.000,0.000,0.000|FS:0,0>`.
   */
  fun parseStatusReport(line: String): GrblStatus? {
    val trimmed = line.trim()
    if (!trimmed.startsWith("<") || !trimmed.endsWith(">")) return null
    val inner = trimmed.substring(1, trimmed.length - 1)
    val parts = inner.split("|")
    if (parts.isEmpty()) return null

    val machineState = parts[0].substringBefore(":")
    var x: Float? = null
    var y: Float? = null
    var z: Float? = null

    for (part in parts.drop(1)) {
      if (part.startsWith("MPos:") || part.startsWith("WPos:")) {
        val coords = part.substringAfter(":").split(",")
        x = coords.getOrNull(0)?.toFloatOrNull()
        y = coords.getOrNull(1)?.toFloatOrNull()
        z = coords.getOrNull(2)?.toFloatOrNull()
        break
      }
    }
    return GrblStatus(state = machineState, x = x, y = y, z = z)
  }

  fun classifyRxLine(line: String): TerminalLineType {
    val trimmed = line.trim()
    return when {
      trimmed.equals("ok", ignoreCase = true) -> TerminalLineType.OK
      trimmed.startsWith("error:", ignoreCase = true) -> TerminalLineType.ERROR
      trimmed.startsWith("ALARM:", ignoreCase = true) -> TerminalLineType.ALARM
      else -> TerminalLineType.RX
    }
  }

  fun formatNumber(value: Float): String {
    return if (value % 1f == 0f) {
      value.toInt().toString()
    } else {
      String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
  }
}
