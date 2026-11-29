import chisel3._
import chisel3.util._

object MidiUtils {
  def midiToFreqDouble(note: Int): // 440 Hz is midi note 69
  Double = (440.0 * math.pow(2, (note - 69) / 12.0))
  def midiToFreq(note: Int): // 440 Hz is midi note 69
  Int = (440.0 * math.pow(2, (note - 69) / 12.0)).toInt
  def midiIncrement(
      hz: Double,
      phaseWid: Int,
      clkHz: Int
  ): // 440 Hz is midi note 69
  BigInt = BigInt(math.round(hz * math.pow(2, phaseWid) / clkHz))

  def maxIncrement(
      phaseWid: Int,
      clkHz: Int
  ): BigInt = midiIncrement(midiToFreqDouble(128), phaseWid, clkHz)

  /** Return the increment for the oscillator.
    *
    * @param phaseWid
    * @param clkHz
    * @return
    */
  def midiLookupTable(
      phaseWid: Int = 32,
      clkHz: Int = Nexys4.clockFrequency
  ): Vec[UInt] = {
    val incLut: Seq[BigInt] = (0 until 128).map { i =>
      val hz = midiToFreqDouble(i)
      midiIncrement(hz, phaseWid, clkHz)
    }
    VecInit(incLut.map(_.U(phaseWid.W)))
  }
}

object DivideByConstant {
  def apply(ioVal: UInt, constantVal: BigInt): UInt = {
    require(constantVal > 0) // we assume uint
    require(ioVal.widthKnown, "DivideByConstant needs a known width")
    val wid = ioVal.getWidth

    if (constantVal.bitLength > wid) {
      0.U
    } else {
      val zeroLSBs =
        constantVal.bigInteger.getLowestSetBit // check number of trailing zeros in const
      val num = ioVal >> zeroLSBs // divide by 2^zeroLSBs
      val denom = constantVal >> zeroLSBs // divide by 2^zeroLSBs

      if (denom == 1) // denom was a power of 2
      {
        num 
      } else 
      {
        // for non-power of2, use constant multiplier to avoid division
        val shiftAmt = num.getWidth + denom.bitLength
        val powerTwo = (BigInt(1) << shiftAmt) // 2^shiftAmt
        val multDenom = powerTwo + denom - 1 // round up to nearest multiple of denominator
        val constMult = multDenom / denom // determine constant multiplier

        val res = constMult.U * num // multiply numerator by constant multiplier
        res >> shiftAmt // divide by 2^shiftAmt
      }

    }
  }
}

/** The first n bits that are set in a large UInt. Out is a bundle of Vecs with
  * len n. out.idx is ordered by idx(0) is first enabled value. And so on. The
  * valid vec is in case not all n notes are on. Therefore it will also
  * prioritize low indices.
  */
class FirstNSetBits(n: Int, w: Int = 128) extends Module {
  val outType = new Bundle {
    val idx = Vec(n, UInt(log2Ceil(w).W))
    val valid = Vec(n, Bool())
  }

  val io = IO(new Bundle {
    val in = Flipped(Decoupled(UInt(w.W)))
    val out = Decoupled(outType)
  })

  object S extends ChiselEnum { val idle, busy, done = Value }
  val state = RegInit(S.idle)

  val bits = Reg(UInt(w.W))
  val cnt = Reg(UInt(log2Up(n).W))
  val idx = Reg(Vec(n, UInt(log2Ceil(w).W)))
  val vld = RegInit(VecInit(Seq.fill(n)(false.B)))

  // lowest set bit as one-hot: x & -x  (maps to a carry chain on FPGA)
  val oh = bits & (~bits + 1.U)
  val rest = bits & ~oh
  /*
8 bit examples
| bits (bin) | dec | ~bits + 1 (bin) | dec | oh (bin)  | dec | rest (bin) | dec |
|------------|-----|-----------------|-----|-----------|-----|------------|-----|
| 0010 1100  | 44  | 1101 0100       | 212 | 0000 0100 | 4   | 0010 1000  | 40  |
| 0001 0110  | 22  | 1110 1010       | 234 | 0000 0010 | 2   | 0001 0100  | 20  |
| 0110 0000  | 96  | 1010 0000       | 160 | 0010 0000 | 32  | 0100 0000  | 64  |
| 1010 1010  | 170 | 0101 0110       | 86  | 0000 0010 | 2   | 1010 1000  | 168 |
| 1111 1111  | 255 | 0000 0001       | 1   | 0000 0001 | 1   | 1111 1110  | 254 |
| 0000 0001  | 1   | 1111 1111       | 255 | 0000 0001 | 1   | 0000 0000  | 0   |
| 1000 0000  | 128 | 1000 0000       | 128 | 1000 0000 | 128 | 0000 0000  | 0   |
| 0000 0000  | 0   | 0000 0000       | 0   | 0000 0000 | 0   | 0000 0000  | 0   |
   */

  io.in.ready := state === S.idle
  io.out.valid := state === S.done
  io.out.bits.idx := idx
  io.out.bits.valid := vld

  switch(state) {
    is(S.idle) {
      when(io.in.fire) {
        bits := io.in.bits
        cnt := 0.U
        vld.foreach(_ := false.B)
        state := S.busy
      }
    }
    is(S.busy) {
      when(bits.orR) {
        // idx(cnt) := OHToUInt(oh)
        // vld(cnt) := true.B
        if (n==1){
          idx(0):=OHToUInt(oh)
          vld(0):=1.B
        }else{
          idx(cnt):=OHToUInt(oh)
          vld(cnt):=1.B
        }
        bits := rest
        cnt := cnt + 1.U
      }
      // stop when nothing is left, or all n slots are filled
      when(!rest.orR || cnt === (n - 1).U) { state := S.done }
    }
    is(S.done) {
      when(io.out.fire) { state := S.idle }
    }
  }
}
