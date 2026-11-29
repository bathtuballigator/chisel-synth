import chisel3._
import chisel3.util._

class UartIO extends DecoupledIO(UInt(8.W))

/** The following code is inspired by ip-contributions code at:
  * https://github.com/freechipsproject/ip-contributions/blob/master/src/main/scala/chisel/lib/uart/Uart.scala
  * With following doc: Receive part of the UART. A minimal version without any
  * additional buffering. Use a ready/valid handshaking.
  *
  * The following code is inspired by Tommy's receive code at:
  * https://github.com/tommythorn/yarvi
  */
class UartRx(frequency: Int, baudRate: Int) extends Module {
  val io = IO(new Bundle {
    val rxd = Input(UInt(1.W))
    val channel = new UartIO()
  })

  val BIT_CNT = ((frequency + baudRate / 2) / baudRate - 1)
  val START_CNT =
    ((3 * frequency / 2 + baudRate / 2) / baudRate - 2) // -2 for the falling delay

  // Sync in the asynchronous RX data
  val rxReg = RegNext(RegNext(io.rxd, 0.U), 0.U)
  val falling = !rxReg && (RegNext(rxReg) === 1.U)

  val shiftReg = RegInit(0.U(8.W))
  val cntReg = RegInit(BIT_CNT.U(20.W)) // have some idle time before listening
  val bitsReg = RegInit(0.U(4.W))
  val valReg = RegInit(false.B)
  val checkingStart = RegInit(false.B)

  when(cntReg =/= 0.U) {
    cntReg := cntReg - 1.U
  }.elsewhen(checkingStart) {
    // Confirm the start bit near its centre before receiving any data.
    // A short low glitch must not consume the next complete UART frame.
    checkingStart := false.B
    when(rxReg === 0.U) {
      cntReg := BIT_CNT.U
      bitsReg := 8.U
    }
  }.elsewhen(bitsReg =/= 0.U) {
    cntReg := BIT_CNT.U
    shiftReg := Cat(rxReg, shiftReg >> 1)
    bitsReg := bitsReg - 1.U
    // the last shifted in
    when(bitsReg === 1.U) {
      valReg := true.B
    }
  }.elsewhen(falling) { // wait 1.5 bits after falling edge of start
    if (START_CNT >= BIT_CNT + 1) {
      // Split the original start delay without changing data sampling times.
      cntReg := (START_CNT - BIT_CNT - 1).U
      checkingStart := true.B
    } else {
      // Preserve the two-clocks-per-bit mode used by accelerated top tests.
      cntReg := START_CNT.U
      bitsReg := 8.U
    }
  }

  when(valReg && io.channel.ready) {
    valReg := false.B
  }

  io.channel.bits := shiftReg
  io.channel.valid := valReg
}
