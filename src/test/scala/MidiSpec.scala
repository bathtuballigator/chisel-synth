import chisel3._
import chiseltest._
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable.ArrayBuffer

/** End-to-end tests: serialized bits on the rx pin -> decoded events. */
class MidiTopSpec extends AnyFlatSpec with ChiselScalatestTester with Matchers {
  // Real MIDI baud, but a low clock so each bit is only 16 cycles (fast sim)
  val ClkHz = 500000
  val Baud = 31250
  val Div = ClkHz / Baud

  /** Written by claude opus
    *
    * @param kind
    * @param ch
    * @param d1
    * @param d2
    */
  case class Ev(kind: String, ch: Int, d1: Int, d2: Int)

  /** Written by claude opus
    *
    * @param dut
    */
  class Driver(dut: MidiTop) {
    val events = ArrayBuffer[Ev]()

    /** Drive rx for one clock cycle and record any output pulses. */
    def tick(rx: Boolean): Unit = {
      dut.io.rx.poke(rx.B)
      val ch = dut.io.channel.peek().litValue.toInt
      val d1 = dut.io.data1.peek().litValue.toInt
      val d2 = dut.io.data2.peek().litValue.toInt
      if (dut.io.noteOn.peek().litToBoolean) {
        events += Ev("on", ch, d1, d2)
      }
      if (dut.io.noteOff.peek().litToBoolean) {
        events += Ev("off", ch, d1, d2)
      }
      dut.clock.step()
    }

    def idle(n: Int): Unit = (0 until n).foreach(_ => tick(true))

    /** One 8N1 frame: start bit, 8 data bits LSB first, stop bit. */
    def sendByte(b: Int): Unit = {
      (0 until Div).foreach(_ => tick(false))
      for (i <- 0 until 8; _ <- 0 until Div) tick(((b >> i) & 1) == 1)
      (0 until Div).foreach(_ => tick(true))
    }

    def send(bytes: Int*): Unit = {
      bytes.foreach(sendByte)
      idle(2 * Div)
    }

    def held: BigInt = dut.io.held.peek().litValue
  }

  /** Written by claude opus
    *
    * @param body
    */
  def run(body: Driver => Unit): Unit = {
    test(new MidiTop(ClkHz, Baud)) { dut =>
      dut.io.rx.poke(true.B)
      dut.reset.poke(true.B)
      dut.clock.step(2)
      dut.reset.poke(false.B)
      val d = new Driver(dut)
      d.idle(Div)
      body(d)
    }
  }

  "MidiTop" should "construct held correctly" in run { d =>
    d.send(0x90)
    var expectedHeld = BigInt(0)
    for (i <- 0 until 3) {
      d.send(i, 0x10)
      expectedHeld = expectedHeld ^ (BigInt(1) << i)
      assert(d.held == expectedHeld)
    }
    d.send(0x80)
    for (i <- 0 until 3) {
      d.send(i, 0x10)
      expectedHeld = expectedHeld ^ (BigInt(1) << i)
      assert(d.held == expectedHeld)
    }
    assert(d.held == 0)
  }

  it should "Unset note on with velocity = 0" in run { d =>
    d.send(0x90, 0x10, 0x00)
    d.events.toSeq shouldBe Seq(Ev("off", 0, 0x10, 0x00))
  }

  it should "Set note on with velocity = 127" in run { d =>
    d.send(0x90, 0x10, 127)
    d.events.toSeq shouldBe Seq(Ev("on", 0, 0x10, 127))
  }

  "MidiTop" should "decode a note on and track it as held" in run { d =>
    d.send(0x90, 0x3c, 0x64) // ch 1, middle C, velocity 100
    d.events.toSeq shouldBe Seq(Ev("on", 0, 60, 100))
    d.held.testBit(60) shouldBe true
  }

  it should "treat note on with velocity 0 as note off" in run { d =>
    d.send(0x90, 0x3c, 0x64)
    d.send(0x90, 0x3c, 0x00)
    d.events.toSeq shouldBe Seq(Ev("on", 0, 60, 100), Ev("off", 0, 60, 0))
    d.held shouldBe BigInt(0)
  }

  it should "handle running status" in run { d =>
    d.send(0x93, 0x3c, 0x50, 0x40, 0x60, 0x3c, 0x00) // ch 4: on C, on E, off C
    d.events.toSeq shouldBe Seq(
      Ev("on", 3, 60, 80),
      Ev("on", 3, 64, 96),
      Ev("off", 3, 60, 0)
    )
    d.held.testBit(64) shouldBe true
    d.held.testBit(60) shouldBe false
  }

  it should "ignore real-time bytes in the middle of a message" in run { d =>
    d.send(0x90, 0xf8, 0x3c, 0xf8, 0x64) // MIDI clock interleaved
    d.events.toSeq shouldBe Seq(Ev("on", 0, 60, 100))
  }

  it should "drop SysEx and not reuse running status after it" in run { d =>
    d.send(0x90, 0x3c, 0x64)
    d.send(0xf0, 0x47, 0x12, 0x34, 0xf7) // Akai-style SysEx
    d.send(0x3c, 0x00) // stray data: must be ignored
    d.send(0x80, 0x3c, 0x00)
    d.events.toSeq shouldBe Seq(Ev("on", 0, 60, 100), Ev("off", 0, 60, 0))
  }

  it should "reject a short glitch on the line" in run { d =>
    d.tick(false);
    d.tick(false) // 2-cycle low pulse, much shorter than half a bit
    d.idle(3 * Div)
    d.send(0x90, 0x3c, 0x64)
    d.events.toSeq shouldBe Seq(Ev("on", 0, 60, 100))
  }
}

/** Parser-level tests, driving bytes directly (no UART). */
class MidiParserSpec
    extends AnyFlatSpec
    with ChiselScalatestTester
    with Matchers {

  /** Takes in iterable of bytes and returns
    *
    * Helper written by claude opus
    *
    * @param bytes
    * @return:
    *   Seq[(status,data1,data2)]
    */
  def sendBytes(bytes: Int*): Seq[(Int, Int, Int)] = {
    val out = ArrayBuffer[(Int, Int, Int)]()
    test(new MidiParser).withAnnotations(Seq(WriteVcdAnnotation)) { dut =>
      dut.io.in.valid.poke(false.B)
      dut.io.in.bits.poke(0.U)
      dut.reset.poke(true.B)
      dut.clock.step()
      dut.reset.poke(false.B)

      def tick(): Unit = {
        if (dut.io.msg.valid.peek().litToBoolean)
          out += ((
            dut.io.msg.bits.status.peek().litValue.toInt,
            dut.io.msg.bits.data1.peek().litValue.toInt,
            dut.io.msg.bits.data2.peek().litValue.toInt
          ))
        dut.clock.step()
      }

      for (b <- bytes) {
        dut.io.in.valid.poke(true.B)
        dut.io.in.bits.poke(b.U)
        tick()
        dut.io.in.valid.poke(false.B)
        tick(); tick()
      }
    }
    out.toSeq
  }

  /** |      Status      |        Message        |    Data 1    |      Data 2      |
    * |:----------------:|:---------------------:|:------------:|:----------------:|
    * |  8n (1000 nnnn)  |       Note Off        |     note     | release velocity |
    * |  9n (1001 nnnn)  |        Note On        |     note     |     velocity     |
    * |  An (1010 nnnn)  |    Poly Aftertouch    |     note     |     pressure     |
    * |  Bn (1011 nnnn)  |  Control Change (cc)  | controller # |      value       |
    * |  Cn (1100 nnnn)  |    Program Change     |   program    |        —         |
    * |  Dn (1101 nnnn)  |   Channel Pressure    |   pressure   |        —         |
    * |  En (1110 nnnn)  |      Pitch Bend       |     LSB      |       MSB        |
    * | F0-7 (1111 nnnn) | System Common Message |     LSB      |       MSB        |
    */

  "MidiParser" should "receive note on and off" in {
    sendBytes(0x90, 0x01, 0x10, 0x80, 0x01, 0x10) shouldBe Seq(
      (0x90, 0x01, 0x10),
      (0x80, 0x01, 0x10)
    )
  }
  "MidiParser" should "receive running status" in {
    // on     1  vel=16  2 vel=17  3   18   off   1   offvel=16
    sendBytes(0x90, 0x01, 0x10, 0x02, 0x11, 0x03, 0x12, 0x80, 0x01,
      0x10) shouldBe Seq(
      (0x90, 0x01, 0x10),
      (0x90, 0x02, 0x11),
      (0x90, 0x03, 0x12),
      (0x80, 0x01, 0x10)
    )
  }
  "MidiParser" should "clear running status on System Common message" in {
    // on   1         2      SysCom dropped
    sendBytes(0x90, 0x01, 0x10, 0x02, 0x11, 0xf0, 0x12) shouldBe Seq(
      (0x90, 0x01, 0x10),
      (0x90, 0x02, 0x11)
    )
  }

  "MidiParser" should "handle one-data-byte messages with running status" in {
    sendBytes(0xc5, 0x07, 0x09) shouldBe Seq((0xc5, 7, 0), (0xc5, 9, 0))
  }

  it should "discard data after a system common message" in {
    sendBytes(0x90, 0x3c, 0x64, 0xf2, 0x10, 0x20, 0x3c, 0x00) shouldBe Seq(
      (0x90, 60, 100)
    )
  }

  it should "ignore data bytes before any status byte" in {
    sendBytes(0x3c, 0x64, 0x90, 0x3c, 0x64) shouldBe Seq((0x90, 60, 100))
  }

}
