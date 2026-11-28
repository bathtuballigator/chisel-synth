import chisel3._
import chisel3.util._

class MidiIO extends Bundle {
  val rx = DecoupledIO(UInt(8.W))
}

/**
  * |     Status     |       Message       |    Data 1    |      Data 2      |
  * | :------------: | :-----------------: | :----------: | :--------------: |
  * | 8n (1000 nnnn) |      Note Off       |     note     | release velocity |
  * | 9n (1001 nnnn) |       Note On       |     note     |     velocity     |
  * | An (1010 nnnn) |   Poly Aftertouch   |     note     |     pressure     |
  * | Bn (1011 nnnn) | Control Change (cc) | controller # |      value       |
  * | Cn (1100 nnnn) |   Program Change    |   program    |        —         |
  * | Dn (1101 nnnn) |  Channel Pressure   |   pressure   |        —         |
  * | En (1110 nnnn) |     Pitch Bend      |     LSB      |       MSB        |
  */
object MidiStatus {
  // **CHANNEL MESSAGES**
  val noteOff = 0x8.U
  val noteOn = 0x9.U
  // unused
  val polyAftertouch = 0xA.U
  val controlChange = 0xB.U  // CC
  val programChange = 0xC.U
  val channelPressure = 0xD.U
  val pitchBend = 0xE.U
  // unused
  val systemMessage = 0xF.U
}

class Status extends Bundle {
  val isStatus = Bool()
  val status
}

class MidiParser extends Module {
  val io = IO(new MidiIO)
  io.rx.ready := true.B  // we do not stall inputs

  private val zeroByte = 0.U(8.W)

  val midiByte = RegInit(zeroByte)
  val status = RegInit(zeroByte)  // the running status. Kept the same until new status arrives. 0 means no status yet.
  val data1 = RegInit(zeroByte)
  val hasData1 = RegInit(0.B)
  val data2 = RegInit(zeroByte)

  when(io.rx.fire) {
    midiByte := io.rx.bits
  }

  /** Program Change and Channel pressure only has data1.
   * 
   * 0xC, 0xD = 1100, 1101
   * 
   * We check that top 3 bits == 110
    */
  val hasTwoData = status(7,7-3) === 0b110.U

  val isStatus = midiByte(7)

  when (isStatus) {
    // we set status and wait for data
    status := midiByte
    hasData1 := false.B
    when ()
  }.elsewhen(!hasData1) {
    // Ready to receive data1
    data1 := midiByte
  }.elsewhen(hasData1) {
    data2 := midiByte
  }

}
