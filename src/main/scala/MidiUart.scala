import chisel3._
import chisel3.util._

class MidiMsg extends Bundle {
  val status = UInt(8.W) // e.g. 0x90 | channel
  val data1 = UInt(7.W) // note / controller number
  val data2 = UInt(7.W) // velocity / value (0 for 1-data-byte messages)
}

/** Turns a MIDI byte stream into complete channel messages. Handles running
  * status, ignores real-time bytes (0xF8-0xFF) wherever they appear, and drops
  * SysEx and system common messages.
  * 
  * in.ready is always true.
  */
class MidiParser extends Module {
  val io = IO(new Bundle {
    val in = Flipped(new UartIO())
    val msg = DecoupledIO(new MidiMsg)
  })
  io.in.ready := true.B

  val status = RegInit(0.U(8.W)) // 0 = no valid running status
  val d1 = Reg(UInt(7.W))
  val haveD1 = RegInit(false.B)
  val outValid = RegInit(false.B)
  val outMsg = Reg(new MidiMsg)

  outValid := false.B

  // Program change (0xC) and channel pressure (0xD) have one data byte
  def twoDataBytes(s: UInt): Bool = {
    val hi = s(7, 4)
    hi =/= 0xc.U && hi =/= 0xd.U
  }

  val b = io.in.bits

  when(io.in.valid) {
    when(b >= 0xf8.U) {
      // real-time (clock, start, stop...): ignore, keep state
    }.elsewhen(b(7)) {
      haveD1 := false.B
      // Channel status sets running status; any system byte (F0-F7) clears it,
      // so SysEx and system-common data bytes are discarded
      status := Mux(b < 0xf0.U, b, 0.U)
    }.elsewhen(status =/= 0.U) {
      when(!twoDataBytes(status)) {
        outMsg.status := status
        outMsg.data1 := b(6, 0)
        outMsg.data2 := 0.U
        outValid := true.B
      }.elsewhen(!haveD1) {
        d1 := b(6, 0)
        haveD1 := true.B
      }.otherwise {
        outMsg.status := status
        outMsg.data1 := d1
        outMsg.data2 := b(6, 0)
        outValid := true.B
        haveD1 := false.B // ready for next running-status message
      }
    }
  }

  io.msg.valid := outValid
  io.msg.bits := outMsg
}

class MidiIO extends Bundle {
  val rx = Input(Bool())
  val noteOn = Output(Bool()) // 1-cycle pulse
  val noteOff = Output(Bool()) // 1-cycle pulse
  val cc = Output(Bool()) // 1-cycle pulse (knobs, some pads)
  val bend = Output(Bool()) // 1-cycle pulse (pitch bend)
  val channel = Output(UInt(4.W))
  val data1 = Output(UInt(7.W)) // note or CC number
  val data2 = Output(UInt(7.W)) // velocity or CC value
  val held = Output(
    UInt(128.W)
  ) // one hot code for which midi notes are held. `bit n = midi note n currently held` (any channel)
}

/** Top level: UART pin in, decoded events and a held-notes bitmap out. */
class MidiTop(clkHz: Int = Nexys4.clockFrequency, baud: Int = Midi.midiBaudRate)
    extends Module {
  val io = IO(new MidiIO)

  val uart = Module(new UartRx(clkHz, baud))
  val parser = Module(new MidiParser)

  uart.io.rxd := io.rx
  parser.io.in <> uart.io.channel

  val m = parser.io.msg

  val msg = Reg(chiselTypeOf(m.bits))
  val msgVld = RegNext(m.fire, false.B)
  when(m.fire) {msg := m.bits}
  m.ready := true.B

  val kind = msg.status(7, 4)

  // Note-on with velocity 0 means note-off
  val isOn = msgVld && (kind === Midi.noteOn.U && msg.data2 =/= 0.U)
  val isOff = msgVld && (kind === Midi.noteOff.U || (kind === Midi.noteOn.U && msg.data2 === 0.U))

  val held = RegInit(VecInit(Seq.fill(128)(false.B)))
  when(isOn) { held(msg.data1) := true.B }
  when(isOff) { held(msg.data1) := false.B }

  io.noteOn := isOn
  io.noteOff := isOff
  io.cc := msgVld && kind === 0xb.U
  io.bend := msgVld && kind === 0xe.U
  io.channel := msg.status(3, 0)
  io.data1 := msg.data1
  io.data2 := msg.data2
  io.held := held.asUInt
}
