import chisel3._
import chisel3.util._

class MidiIO extends Bundle {
  val in = Flipped(new UartIO())
  val msg = DecoupledIO(new MidiMsg())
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
  val io = IO(new MidiIO)
  io.in.ready := true.B // we do not stall inputs

  private val zeroByte = 0.U(8.W)
  private val zeroStatus = zeroByte.asTypeOf(new Status)

  val status = RegInit(
    zeroStatus
  ) // the running status. Kept the same until new status arrives. 0 means no status yet.
  val data1 = RegInit(zeroByte)
  val hasData1 = RegInit(0.B)
  val data2 = RegInit(zeroByte)
  val outMsg = Reg(new MidiMsg)

  val outValid = RegInit(0.B)

  val midiByte = io.in.bits

  /** Program Change and Channel pressure only has data1.
    *
    * 0xC, 0xD = 1100, 1101
    *
    * 1100 AND 1101 = 1100
    *
    * We check that middle bits =/= 0b10
    */
  val hasTwoData = (status.status.asUInt)(2, 1) =/= 0b10.U

  val isStatus = midiByte(7)
  val isSystem = status.status === MidiStatus.systemMessage
  val channelLt8 = status.channel < 8.U
  val isSystemCommon = isSystem && channelLt8
  val isSystemRealTime = isSystem && !channelLt8

  when(io.in.fire) {
    when(isStatus) {
      when(isSystemCommon) { // system-common clears running status
        status := zeroStatus // we do not care about status until we get a channel status
        hasData1 := false.B
      }.elsewhen(isSystemRealTime) {} // We ignore real time messages
        .otherwise {
          // we set status and wait for data
          status := midiByte
          hasData1 := false.B
        }
    }.elsewhen(
      status.asUInt =/= 0.U
    ) { // it is not a status msg and we have not received any data yet
      when(!hasTwoData) { // we can just pass data1 directly
        outMsg.status := status
        outMsg.data1 := midiByte(6, 0)
        outMsg.data2 := 0.U
        outValid := true.B
      }.elsewhen(!hasData1) {  // status has two datas. we need to save data1
        data1 := midiByte(6, 0)
        hasData1 := true.B
      }.otherwise {  // we have data1. We forward data2 and are ready for data1 again
        outMsg.status := status
        outMsg.data1 := data1
        outMsg.data2 := midiByte(6, 0)
        outValid := true.B
        hasData1 := false.B  // ready for data1 again
      }
    }
  }

  io.msg.valid := outValid
  io.msg.bits := outMsg

}


