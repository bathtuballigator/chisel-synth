import chisel3._
import chisel3.util._

class MidiParserIO extends Bundle {
  val in = Flipped(new UartIO())
  val msg = DecoupledIO(new MidiMsg)
}
class MidiIO extends Bundle {
  val rx = Input(Bool())
  val noteOn = Output(Bool())
  val noteOff = Output(Bool())
  val channel = Output(UInt(4.W))
  val data1 = Output(UInt(7.W))
  val data2 = Output(UInt(7.W))
  val held = Output(
    UInt(128.W)
  ) // `bit n = midi note n currently held`. Across all channels.
}

/** |     Status     |       Message       |    Data 1    |      Data 2      |
  * |:--------------:|:-------------------:|:------------:|:----------------:|
  * | 8n (1000 nnnn) |      Note Off       |     note     | release velocity |
  * | 9n (1001 nnnn) |       Note On       |     note     |     velocity     |
  * | An (1010 nnnn) |   Poly Aftertouch   |     note     |     pressure     |
  * | Bn (1011 nnnn) | Control Change (cc) | controller # |      value       |
  * | Cn (1100 nnnn) |   Program Change    |   program    |        —         |
  * | Dn (1101 nnnn) |  Channel Pressure   |   pressure   |        —         |
  * | En (1110 nnnn) |     Pitch Bend      |     LSB      |       MSB        |
  */
object MidiStatus extends ChiselEnum { // 3.W
  // **CHANNEL MESSAGES**
  val noteOff = Value
  val noteOn = Value
  // unused
  val polyAftertouch = Value
  val controlChange = Value // CC
  val programChange = Value
  val channelPressure = Value
  val pitchBend = Value
  // unused
  val systemMessage = Value
}

class Status extends Bundle {
  val isStatus = Bool() // 1
  val status = MidiStatus() // sss
  val channel = UInt(4.W) // nnnn
}

class MidiMsg extends Bundle {
  val status = new Status()
  val data1 = UInt(7.W)
  val data2 = UInt(7.W)
}

class MidiParser extends Module {
  val io = IO(new MidiParserIO)
  io.in.ready := true.B // we do not stall inputs

  private val zeroByte = 0.U(8.W)
  private val zeroStatus = zeroByte.asTypeOf(new Status)

  val statusReg = RegInit(
    zeroStatus
  ) // the running status. Kept the same until new status arrives. 0 means no status yet.
  val data1 = RegInit(zeroByte)
  val hasData1 = RegInit(0.B)
  val outMsg = Reg(new MidiMsg)

  val outValid = RegInit(0.B)
  outValid := false.B // default val

  val midiByte = io.in.bits

  /** Program Change and Channel pressure only has data1.
    *
    * 0xC, 0xD = 1100, 1101
    *
    * 1100 AND 1101 = 1100
    *
    * We check that middle bits =/= 0b10
    */
  val hasTwoData = (statusReg.status.asUInt)(2, 1) =/= 0b10.U

  // We need to check the current incoming status and not the saved
  val isStatus = midiByte(7)
  val statusIn = midiByte.asTypeOf(new Status)
  val isSystem = isStatus && statusIn.status === MidiStatus.systemMessage
  val channelLt8 = statusIn.channel < 8.U
  val isSystemCommon = isSystem && channelLt8
  val isSystemRealTime = isSystem && !channelLt8

  when(io.in.fire) {
    when(isSystemRealTime) {} // We ignore real time messages
      .elsewhen(isStatus) {
        hasData1 := false.B
        when(isSystemCommon) { // system-common clears running status
          statusReg := zeroStatus // we do not care about status until we get a channel status
        }.otherwise {
          // we set status and wait for data
          statusReg := midiByte.asTypeOf(new Status)
        }
      }
      .elsewhen( // it is not a status msg and we have not received any data yet
        statusReg.asUInt =/= zeroStatus.asUInt
      ) {
        when(!hasTwoData) { // we can just pass data1 directly
          outMsg.status := statusReg
          outMsg.data1 := midiByte(6, 0)
          outMsg.data2 := 0.U
          outValid := true.B
        }.elsewhen(!hasData1) { // status has two datas. we need to save data1
          data1 := midiByte(6, 0)
          hasData1 := true.B
        }.otherwise { // we have data1. We forward data2 and are ready for data1 again
          outMsg.status := statusReg
          outMsg.data1 := data1
          outMsg.data2 := midiByte(6, 0)
          outValid := true.B
          hasData1 := false.B // ready for data1 again
        }
      }
  }

  io.msg.valid := outValid
  io.msg.bits := outMsg

}

/** Top level Midi. Sends out data and held notes. data1 and data2 comes from
  * real constructed messages but brings no guarantees that it is notes.
  *
  * io.held should be used to keep track of which notes are held.
  *
  * @param clkHz
  * @param baud
  */
class MidiTop(clkHz: Int = Nexys4.clockFrequency, baud: Int = Midi.midiBaudRate)
    extends Module {
  val io = IO(new MidiIO)

  val uart = Module(new UartRx(clkHz, baud))
  val parser = Module(new MidiParser)

  uart.io.rxd := io.rx
  parser.io.in <> uart.io.channel

  val m = parser.io.msg
  val msg = Reg(new MidiMsg)
  val msgValid = RegNext(m.fire, false.B)

  when(m.fire) {
    msg := m.bits
  }
  m.ready := true.B

  val kind = msg.status.status

  // Handle note-on with velocity=0 means note-off
  // We only want one pulse per msg. Therefore `msgValid && `
  val isOn = msgValid && (kind === MidiStatus.noteOn && (msg.data2 =/= 0.U))
  val isOff =
    msgValid && (kind === MidiStatus.noteOff || (kind === MidiStatus.noteOn && msg.data2 === 0.U))

  val held = RegInit(VecInit(Seq.fill(128)(0.B)))
  when(isOn) {
    held(msg.data1) := true.B
  }
  when(isOff) {
    held(msg.data1) := false.B
  }

  io.noteOn := isOn
  io.noteOff := isOff
  io.channel := msg.status.channel
  io.data1 := msg.data1
  io.data2 := msg.data2
  io.held := held.asUInt
}
