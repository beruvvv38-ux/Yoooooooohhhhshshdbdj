package com.example

import com.example.grbl.GrblProtocol
import com.example.grbl.JogAxis
import com.example.grbl.TerminalLineType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GrblProtocolTest {

  @Test
  fun `pen commands match servo PWM specification`() {
    assertEquals("M3 S0", GrblProtocol.PEN_UP_COMMAND)
    assertEquals("M3 S1000", GrblProtocol.PEN_DOWN_COMMAND)
    assertEquals(0x18.toByte(), GrblProtocol.SOFT_RESET_BYTE)
    assertEquals(115200, GrblProtocol.DEFAULT_BAUD_RATE)
  }

  @Test
  fun `jog commands format positive and negative steps cleanly`() {
    assertEquals("\$J=G91 G21 X10 F1200", GrblProtocol.buildJogCommand(JogAxis.X, true, 10f))
    assertEquals("\$J=G91 G21 Y-0.1 F1200", GrblProtocol.buildJogCommand(JogAxis.Y, false, 0.1f))
    assertEquals("\$J=G91 G21 Z1 F1200", GrblProtocol.buildJogCommand(JogAxis.Z, true, 1f))
  }

  @Test
  fun `gcode parser strips comments and blank lines`() {
    val sample =
      """
      %
      ; Header comment
      G21 (millimeters)
      G90
      M3 S0 ; pen up
      (full line comment)
      
      G0 X10 Y20
      %
      """.trimIndent()

    val lines = GrblProtocol.parseGcodeLines(sample)
    assertEquals(listOf("G21", "G90", "M3 S0", "G0 X10 Y20"), lines)
    assertNull(GrblProtocol.sanitizeGcodeLine("   ; only comment"))
  }

  @Test
  fun `status report parser extracts state and coordinates`() {
    val status = GrblProtocol.parseStatusReport("<Run|MPos:12.500,-4.250,0.000|FS:1200,1000>")
    assertEquals("Run", status?.state)
    assertEquals(12.5f, status?.x)
    assertEquals(-4.25f, status?.y)
    assertEquals(0f, status?.z)
  }

  @Test
  fun `rx line classifier distinguishes ok error and alarm`() {
    assertEquals(TerminalLineType.OK, GrblProtocol.classifyRxLine("ok"))
    assertEquals(TerminalLineType.ERROR, GrblProtocol.classifyRxLine("error:20"))
    assertEquals(TerminalLineType.ALARM, GrblProtocol.classifyRxLine("ALARM:1"))
    assertEquals(TerminalLineType.RX, GrblProtocol.classifyRxLine("$100=80.000"))
  }
}
