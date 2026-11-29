import chisel3._

class SynthIO(sampleWid: Int) extends Bundle {
  val increment = Input(UInt(32.W)) // Precomputed phase increment, as on main.
  val gate = Input(Bool())
  val sample=Output(SInt(sampleWid.W))
  val active = Output(Bool())
}

// A precomputed phase increment drives the oscillator; ADSR scales its sample.
class Synth(
    sampleWid: Int = 8, // default to 8 bit
    clockFrequency: Int = Nexys4.clockFrequency, // Hz
    voice: OscillatorType = OscillatorType.Square,
    envelope: AdsrConfig = AdsrConfig()
) extends Module {
  val io = IO(new SynthIO(sampleWid))

  val osc =
    Module(
      new Oscillator(
        sampleWid = sampleWid,
        clkFreq = clockFrequency,
        oscType = voice,
        amp=((1 << (sampleWid - 1)) - 1),
        phaseWid=32
      )
    )
    
  val active = if (envelope.enabled) {
    val adsr = Module(new ADSREnvelope(
      envelope.attackMs, envelope.decayMs, envelope.sustain.toDouble,
      envelope.releaseMs, clockHz = clockFrequency
    ))
    adsr.io.gate := io.gate
    val level = adsr.io.level
    // Widen the unsigned gain before treating it as signed. This keeps the
    // oscillator's negative samples negative and maps full gain to unity.

    // val scaled = (osc.io.sample * level.zext) >> level.getWidth
    
    // avoids asymmetry of signed mult by using magnitude and applying sign after
    val prod=osc.io.sample*level.zext
    val mag=Mux(prod < 0.S, -prod, prod)
    val scaledMag=mag>>level.getWidth
    val scaled=Mux(prod< 0.S,-scaledMag,scaledMag)

    io.sample := Mux(adsr.io.active, scaled, 0.S)
    adsr.io.active
  } else {
    io.sample := Mux(io.gate, osc.io.sample, 0.S)
    io.gate
  }
  osc.io.increment := Mux(io.gate || active, io.increment, 0.U)
  io.active := active
}
