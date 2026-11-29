# Group 12 - Parameterizable Live Controlled Synthesizer
> we are group 13 on learn

## Contributors

- Lubaba Fairuz (s235484) (`Luba0014` and `s235484`)
- Nafissatou Wassa (s235477) (`nafissa21`)
- Zyra Martin (s241487) (`zmartin96`)
- Rose Timlin (s260105) (`bathtuballigator`)
- Lasse Nørbjerg (253860) (`lassenorbjerg`)

> [!note]
> Pull request [#46](https://github.com/bathtuballigator/chisel-synth/pull/46/changes) was implemented by `nafissa21` but git was set up for a wrong email. The commit is therefore not attributed to her. 
> It contains +137 lines.

## Description
This project will use chisel generators, combined with a human-writeable config file, to generate a customizable synthesizer on an FPGA board.

The synthesizer will have a maximum of 3 voices, which can be:
1. sine
2. square
3. sawtooth
4. triangle
  
The user can also define an envelope (Attack, Decay, Sustain, and Release parameters) for each voice.

The synthesizer can receive MIDI notes through UART.

It can be played live with a MIDI controller by connecting the FPGA to a computer that is forwarding the MIDI notes to the FPGA.

## Setup

![image](docs/setup.drawio.svg)
<!-- think about tenses -->
0. RTL code has been generated from a specific config file and synthesized onto the FPGA
1. Midi input is going into the PC through UART
   - It is possible to send PC keystrokes as Midi instead
2. PC is forwarding Midi to the FPGA through UART
3. FPGA is reading Midi and producing audio through its audio port
4. Aux cable goes back into PC as line-in
    - Aux cable can also be plugged into speakers
    - Playback has to be enabled for line-in to play through speakers




## Table of contents
=======================

- [Group 12 - Parameterizable Live Controlled Synthesizer](#group-12---parameterizable-live-controlled-synthesizer)
  - [Contributors](#contributors)
  - [Description](#description)
  - [Setup](#setup)
  - [Table of contents](#table-of-contents)
  - [Glossary](#glossary)
  - [Dependencies](#dependencies)
    - [JDK 11 or newer](#jdk-11-or-newer)
    - [SBT](#sbt)
    - [Synthesis tool](#synthesis-tool)
    - [Python](#python)
    - [Venv](#venv)
  - [Requirements](#requirements)
  - [How to Run](#how-to-run)
    - [Examples](#examples)
  - [File Structure](#file-structure)
- [Using the Synthesizer](#using-the-synthesizer)
  - [Configuration](#configuration)
  - [Running the project](#running-the-project)
    - [Run tests](#run-tests)
- [Implementation](#implementation)
  - [Design](#design)
  - [Schematic](#schematic)
  - [Oscillator Implementation](#oscillator-implementation)
    - [Square Wave](#square-wave)
    - [Triangle Wave](#triangle-wave)
    - [Sawtooth Wave](#sawtooth-wave)
    - [Sine Wave](#sine-wave)
  - [PWM Generator Implementation](#pwm-generator-implementation)
  - [Nexys DDR4 Audio Output Specs](#nexys-ddr4-audio-output-specs)
  - [Midi](#midi)
    - [Channel Messages](#channel-messages)
    - [Running status](#running-status)
    - [Status has precedence](#status-has-precedence)
    - [System Messages](#system-messages)
      - [System Common Messages](#system-common-messages)
      - [System Real-Time Messages (top priority)](#system-real-time-messages-top-priority)
    - [What our implementation does](#what-our-implementation-does)
  - [Polyphony](#polyphony)
  - [Testing](#testing)
- [Software Modeling](#software-modeling)
  - [Scala Simulation](#scala-simulation)
  - [Analysis In Python](#analysis-in-python)
    - [Signal Generation](#signal-generation)
    - [FFT](#fft)
    - [Comparison](#comparison)
- [Discussion](#discussion)
  - [Original Design Proposal](#original-design-proposal)
    - [Different Voices](#different-voices)
    - [Configurable Voices and Envelope Presets](#configurable-voices-and-envelope-presets)
    - [Selective Voice Generation](#selective-voice-generation)
    - [Presets Mapping](#presets-mapping)
  - [Hardware Utilization](#hardware-utilization)
  - [Future prospects](#future-prospects)
    - [Desired Fixes](#desired-fixes)
    - [Desired Features](#desired-features)
  - [Acknowledgements](#acknowledgements)
  - [AI Acknowledgements](#ai-acknowledgements)
- [Sources](#sources)

=======================

## Glossary

| Term            | Alias     | Description                                                                                                                               |
| --------------- | --------- | ----------------------------------------------------------------------------------------------------------------------------------------- |
| Config file     | .env file, spreadsheet | A file configuring the synthesizer. Voice types and Envelope                                                                              |
| MIDI            | midi      | Serial protocol. Here used for sending on/off signals for specific notes. Protocol also has 16 channels and velocity which is unused here |
| Midi Controller | Keyboard  | A device capable of sending Midi signals through a cable. Usually a Piano or Drumpad layout                                               |
| ADSR Envelope   | Envelope  | Volume over time. Attack, decay and release are measured in ms. Sustain is a level from 0 to 1. ![alt text](docs/adsr_envelope.png)[^envelopeImg] |
| Synthesizer     | synth     | Describing the whole project running on the FPGA                                                                                          |
|                 |           |                                                                                                                                           |



## Dependencies

For more info see https://github.com/schoeberl/chisel-lab/blob/master/Setup.md

### JDK 11 or newer

We recommend using Java 11 or later LTS releases. [Adoptium](https://adoptium.net/) (formerly AdoptOpenJDK).

### SBT

You can download it [here](https://www.scala-sbt.org/download.html).

### Synthesis tool
We used [Vivado 2025-1](https://www.amd.com/en/support/downloads/adaptive-socs-and-fpgas/development-tools/2025-1.html)

### Python

[python download](https://www.python.org/downloads/)
Python 3.11 has been used for this project.

### Venv

```
python -m venv .venv
```

**Activate Venv Powershell**
```ps1
.\.venv\Scripts\activate.ps1
```
**Activate Venv Unix**
```sh
source ./.venv/bin/activate
```

**Install requirement**
Assuming venv activated and in root of project
```sh
pip install -r ./scripts/requirements.txt
```

## Requirements

- [Dependencies](#dependencies) have been setup
- [Nexys4 DDR FPGA board](https://digilent.com/reference/programmable-logic/nexys-4-ddr/reference-manual)
- Midi Keyboard (optional)
- Aux cable

## How to Run

Look at [Configuration](#configuration) for how to configure the synth sound.

1. Run
```
sbt "runMain Nexys4Gen"
```
This writes a `.sv` file to `generated/`.

2. Synthesize and program onto FPGA
3. (Optional) Plug Midi controller into PC
4. Activate [Venv](#venv)
5. Run midi forwarding script
```
python ./scripts/midi_forward.py
```

> ```
> usage: midi_forward.py [-h] [-p PORT] [-f FILE] [-c [CHANNELS ...]]
> 
> Forward MIDI to the FPGA over serial.
> 
> If a MIDI controller is detected:
> - It will default to forwarding MIDI from controller.
> If no controller is detected:
> - It will default to forwarding PC Keyboard as MIDI input
> 
> > piano layout: bottom row starts at Z = C4 (MIDI 60),
> > top row starts at Q = C5. Black keys sit on the row above.
> > bottom octave: Z S X D C V G B H N J M , L . æ -
> 
> Control Keys:
> - f1
>     - starts/stops playing given midi file
>     - stopping does not automatically send off notes (complement with f3)
> - f2
>     - swap between MIDI controller and PC Keyboard as input
> - f3
>     - hard resets all keys to off
> - esc
>     - reset keys and exit program 
> 
> options:
>   -h, --help            show this help message and exit
>   -p PORT, --port PORT  serial port of the Nexys (default: COM11)
>   -f FILE, --file FILE  MIDI file path or song name in midi/ (default: RushE)
>   -c [CHANNELS ...], --channels [CHANNELS ...]
>                         MIDI file channels to play, none given = all (default: [0, 1])
> ```

6. Jam🎶

### Examples

> [!note]
> .sv files found in `/generated`
> > Use `xdc_files/Nexys4DDR_latest.xdc`

> [!note]
> .mid files found in `/scripts/midi`
> > Can be given as they are written here with the `-f` option 


| Name                  | .sv file    | .mid file          | Notes                                             |
| --------------------- | ----------- | ------------------ | ------------------------------------------------- |
| Pokemon Battle        | bass        | PokemonBattle      |                                                   |
| Techno                | bass        | blah-blah-blah     |                                                   |
| Zelda Ocarina         | flute       | zelda              |                                                   |
| Rush E                | threeVoices | RushE              | It is messy by design :p                          |
| Square wave (No ADSR) | synth       |                    |                                                   |
| Mario                 | synth       | mario-title-screen |                                                   |
| Strings               | strings     |                    | Sounds nice when playing chords and holding notes |
| Soft Techno Drum      | drum        |                    | Sounds nice when playing chords chopstick style.  |



## File Structure

`.xdc` files are saved in `xdc_files/`. In case inputs change between branches etc. we want to keep them fairly tied to a feature. But we have a latest one `Nexys4DDR_latest.xdc`.

The generated system verilog files are in `generated/`.

Helper scripts, along with the midi script, are in `scripts/`.

Config files are in `config/`.

Images are in `docs/`.

The rest is typical chisel file structure

>  ```
> my-project/
> ├── build.sbt
> ├── project/
> │   └── build.properties
> ├── src/
> │   ├── main/
> │   │   └── scala/
> │   │       ├── MyTop.scala # UpperCamelCase, matches top-level class
> │   │       ├── MyModule.scala
> │   │       └── MyBundle.scala
> │   └── test/
> │       └── scala/
> │           ├── MyTopSpec.scala
> │           └── MyModuleSpec.scala
> ├── .gitignore
> └── README.md   
> ```

# Using the Synthesizer

## Configuration

The synthesizer is configured through `synth.env` in the root of the project.
Each voice can have its own waveform and ADSR settings.

**Example for one voice**

```dotenv
VOICE_COUNT=1
VOICE_0_TYPE=square
VOICE_0_ENVELOPE_ENABLED=true
VOICE_0_ATTACK_MS=10
VOICE_0_DECAY_MS=100
VOICE_0_SUSTAIN=0.7
VOICE_0_RELEASE_MS=200
```

To change the settings you have to open `synth.env` and edit the values. For example,
change `VOICE_0_TYPE=square` to `VOICE_0_TYPE=sine` to use a sine wave.

Then save the file, regenerate the hardware, rebuild the bitstream in Vivado and
program the FPGA with the new bitstream to apply the changes.

On Unix systems, we can select a different config file with:

```sh
export SYNTH_CONFIG=my/config/path
make
```

On Powershell:

```
$env:SYNTH_CONFIG = "my/config/path"
make
Remove-Item Env:SYNTH_CONFIG
```


Just replace `my/config/path` with the path to the config file and then run the sbt commands from the same terminal.

| Setting                    | Values                                       | Default  |
| -------------------------- | -------------------------------------------- | -------- |
| `AMOUNT_FREQ`              | 1-16 notes for the switch-based MVP          | `16`     |
| `ROOT_MIDI_NOTE`           | First MVP note, 0-127 (`60` = C4, `69` = A4) | `69`     |
| `VOICE_COUNT`              | 1-3 voices                                   | `1`      |
| `VOICE_n_TYPE`             | `square`, `sine`, `sawtooth` or `triangle`   | `square` |
| `VOICE_n_ENVELOPE_ENABLED` | `true` for ADSR, `false` to turn it off      | `false`  |
| `VOICE_n_ATTACK_MS`        | Attack time in whole ms, 0 or higher         | `10`     |
| `VOICE_n_DECAY_MS`         | Decay time in whole ms, 0 or higher          | `100`    |
| `VOICE_n_SUSTAIN`          | Sustain level, 0-1                           | `0.7`    |
| `VOICE_n_RELEASE_MS`       | Release time in whole ms, 0 or higher        | `200`    |

The defaults are used when a setting is left out. `AMOUNT_FREQ` and `ROOT_MIDI_NOTE`
are kept for the older switch-based MVP. The MIDI synth uses the notes received
over UART. For the MVP, `ROOT_MIDI_NOTE + AMOUNT_FREQ - 1` cannot exceed 127.

To add another voice, we would have to increase `VOICE_COUNT` and add the same settings with
`VOICE_1_`, then use `VOICE_2_` for a third voice. etc.

## Running the project

### Run tests

Run all tests from the root of the project:

```sh
sbt test
```

Or run a test group separately:

**Configuration loading**

```sh
sbt "testOnly SynthConfigSpec SynthConfigHardwareSpec"
```

**Oscillator waveforms**

```sh
sbt "testOnly OscillatorWaveformSpec SquareOscSpec"
```

**MIDI input**

```sh
sbt "testOnly MidiTopSpec MidiParserSpec"
```

**ADSR envelopes**

```sh
sbt "testOnly ADSREnvelopeSpec SynthEnvelopeSpec"
```

**PWM mixing**

```sh
sbt "testOnly PWMGeneratorSpec PWMSpec"
```

See [Testing](#testing) for a short description of each group.

# Implementation

## Design

- We use a readable `.env` file so the voices and envelopes can be configured
  before building. Only the selected waveform voices are generated.
- MIDI pitch values are calculated in Scala before generation. The oscillators
  use these precomputed values to avoid a hardware divider for pitch changes.
- One note selector is shared between the voice banks to avoid duplicating it.
  Notes keep their slots during release so the fade-out can finish.
- Each note's envelope is applied before mixing, allowing notes to be at
  different envelope stages at the same time.
- The mixed samples are normalized by the number of oscillator inputs to keep
  the result within the PWM range.
- We use a 25 MHz core clock to address the timing problems at 50 MHz. An MMCM
  produces this clock from the board's 100 MHz oscillator.

## Schematic

![image](docs/hierarchy.drawio.svg)

## Envelope implementation
An oscillator on its own plays at full volume the instant a key goes down and
stops the instant it comes up. The **envelope** is a volume curve applied to each
note that shapes how it starts, how it settles while the key is held, and how it
ends. The oscillator keeps producing the same wave but the envelope decides how
loud it is at each moment.

### The four settings

![A note's volume curve (envelope)](docs/adsr_envelope.png)[^envelopeImg]
The envelope is called **ADSR** after its four settings:

| Stage | Config key | Unit | What it does |
| --- | --- | --- | --- |
| **A**ttack | `ATTACK_MS` | milliseconds | Time for the volume to rise from silence to full after the key goes down |
| **D**ecay | `DECAY_MS` | milliseconds | Time to fall from full volume to the sustain level |
| **S**ustain | `SUSTAIN` | level, 0 to 1 | The volume held for as long as the key stays down |
| **R**elease | `RELEASE_MS` | milliseconds | Time to fade to silence after the key comes up, from wherever the volume was |

Attack, decay and release are **times** and Sustain is a **level**.
For example "Sustain 0.7" means "hold at 70% of full volume".

- **Sustain 1.0** means there is no dip after the attack, and the decay has no
  effect. **Sustain 0** means the note dies away by itself after the decay, even
  if the key is still held.

### Trying out envelope settings

To get a feel for what the four settings do, we tried out different values on
the browser synthesizer [Sympathetic Synthesizer System Mk II](https://sodaphonic.com/instruments/synth)
from Sodaphonic before choosing them for our own configs. You can do the same:
pick a waveform, set the envelope sliders, play a few notes, and then copy the
shape you like into `synth.env`.

Use the attack, decay, sustain and release sliders in the section called
**Volume Filter**, which control the volume. The ADSR in the **Filter** section
shapes the brightness instead and has no counterpart in our synthesizer. The
website's sliders may not be in milliseconds, so use it to judge the *shape* of
the sound. Here, attack, decay and release are in milliseconds and sustain is a
level from 0 to 1.

### Setting it in the project

The settings live in [`synth.env`](synth.env), one block per voice
(`VOICE_0_`, `VOICE_1_`, `VOICE_2_`). See [configuration.md](docs/configuration.md)
for the full file format.

```dotenv
VOICE_COUNT=1
VOICE_0_TYPE=square
VOICE_0_ENVELOPE_ENABLED=true
VOICE_0_ATTACK_MS=10
VOICE_0_DECAY_MS=100
VOICE_0_SUSTAIN=0.7
VOICE_0_RELEASE_MS=200
```

1. Edit the values in `synth.env`.
2. Check what the project will read: `sbt "runMain ShowSynthConfig"`.
3. Regenerate the hardware: `sbt "runMain Nexys4Gen"`, then rebuild and program
   the FPGA.

Rules for the values:

- Times are whole, non-negative milliseconds. Sustain is a decimal from 0 to 1.
- `ENVELOPE_ENABLED=false` bypasses the envelope. The voice is then at full
  volume while the key is held and silent otherwise. The ADSR values are kept, so
  you can switch it on later without retyping them.
- The envelope updates 1000 times per second, so times are accurate to about
  1 ms. The longest possible stage is about 65 seconds.

### Under the hood

The module `ADSREnvelope` is a small state machine (idle, attack, decay, sustain,
release) with a 16-bit level register that moves up or down by a fixed step on
each 1 kHz tick.

| Signal | Direction | Meaning |
| --- | --- | --- |
| `gate` | in | High while the key is held |
| `level` | out | The current volume, 0 up to full scale |
| `active` | out | High from key-down until the release has finished |

- Releasing the key in any stage starts the release from the current level, with
  no jump. Pressing again during a release restarts the attack from the current
  level.
- `Synth` multiplies the oscillator sample by `level`, so a level of 0 is silence
  and full scale is the oscillator's full amplitude.
- Each note slot has its own envelope. A released note keeps its pitch and its
  slot, and the PWM output stays on, until `active` drops, so the release is not
  cut off.

## Oscillator Implementation
The oscillators work by using a phase accumulator that increments by a specified amount each clock cycle. The increment value is calculated based on the desired output frequency and the clock frequency. The clock frequency is constant, so we can modify the increment via a dynamic frequency input without having a divider in hardware. The output waveform is generated by mapping the phase accumulator to the corresponding waveform values (sine, square, sawtooth, triangle) and generating the corresponding oscillator.
### Square Wave
The square wave oscillator uses the MSB of the phase accumulator to determine whether to output a positive or negative amplitude, effectively creating a square wave. The rest of the bits in the phase accumulator are ignored.
### Triangle Wave
The triangle wave oscillator uses the MSB of the phase accumulator to determine the direction of a linear ramp that is generated by the remaining bits of the phase accumulator. The output is scaled to the desired amplitude and centered around zero.
### Sawtooth Wave
The sawtooth wave oscillator uses all bits of the phase accumulator to create a linear ramp that is scaled to the desired amplitude and centered around zero. The output ramps up linearly from the minimum to the maximum value over one period of the waveform via a simple accumulator.
### Sine Wave
The sine wave oscillator uses a lookup table to map the phase accumulator to the corresponding sine values. The MSBs of the phase accumulator are used to index into the sine table. This is done to reduce the size of the lookup table while still providing a smooth sine wave output. The sine table is generated at elaboration time and contains precomputed sine values scaled to the desired amplitude. The output is centered around zero and has the specified sample width.


## PWM Generator Implementation
The PWM generator takes the summed output of multiple oscillators and generates a PWM signal based on the normalized value of the summed samples. The summed samples are first converted from signed to unsigned by adding a constant offset. The PWM duty cycle is then calculated based on the normalized value, and a counter is used to generate the PWM output. The PWM output is a single bit that is set high or low based on an input signal. The PWM accounts for the number of voices (oscillators) by normalizing the summed samples to ensure that the output remains within the expected range. Since the number of voices is constant after elaboration, normalization can occur without dividing in hardware. The PWM output is high when the counter is less than the calculated duty cycle and low otherwise, creating a pulse-width modulated signal that represents the combined output of the oscillators.



## Nexys DDR4 Audio Output Specs

-  Pin A11 is connected to AUD_PWM, which is the input to an analog low-pass filter[^nexys4Pwm]
![plot of filtering strength in proportion to frequency of a low-pass filter](docs/ddr4_output_filtering.png)
[^nexys4Pwm]


> [!CAUTION]
> `AUD_PWM` should be high impedance (`Z`) for logic `1` and driven low for logic `0`.
> [^nexys4Pwm]

> [!NOTE]
> `AUD_SD` must be connected to logic `1` for enabled audio.

> [!WARNING]
> Precautions ignored in the following example
> 
> i.e. we set AUD_PWM high and ignore AUD_SD

Generating a signal is simple
- Connect output to a PWM generator
  - setting the duty cycle from the current mixed audio sample

Sample verilog code included below

```verilog
module pwm_module( 
input clk,
input [10:0] PWM_in, 
output reg PWM_out
);

reg [10:0]new_pwm=0;
reg [10:0] PWM_ramp=0; 
always @(posedge clk) 
begin
    if (PWM_ramp==0)new_pwm<=PWM_in;
      PWM_ramp <= PWM_ramp + 1'b1;
      PWM_out<=(new_pwm>PWM_ramp);
end

endmodule
```

- No hard specs on what frequencies need to be met by hardware
- Datasheet recommends[^nexys4Pwm]
  - PWM frequency at least one order of magnitude higher than produced audio
  - System clock in the MHz should meet this constraint with plenty of room

## Midi

Midi is a standard for musical interfaces[^midiSpec].

Midi is sent as a byte. With two types
```
1sss nnnn  // status
0ddd dddd  // data
```

`sss` is one of 8 status types. `nnnn` is one of 16 channels. `ddd dddd` is the data. Status messages have MSB=1. Data has MSB=0. This means that we only have 7 bits per data packet. Making each channel able to have 128 distinct notes.

The protocol starts messages off with a status (MSB=1). Followed by 1-2 data packets (MSB=0).

### Channel Messages

|     Status     |       Message       |    Data 1    |      Data 2      |
| :------------: | :-----------------: | :----------: | :--------------: |
| 8n (1000 nnnn) |      Note Off       |     note     | release velocity |
| 9n (1001 nnnn) |       Note On       |     note     |     velocity     |
| An (1010 nnnn) |   Poly Aftertouch   |     note     |     pressure     |
| Bn (1011 nnnn) | Control Change (cc) | controller # |      value       |
| Cn (1100 nnnn) |   Program Change    |   program    |        —         |
| Dn (1101 nnnn) |  Channel Pressure   |   pressure   |        —         |
| En (1110 nnnn) |     Pitch Bend      |     LSB      |       MSB        |

> Table generated by opus 5.5


### Running status
> E.g. we want to send `noteOn` signal for multiple notes

Additional status bytes of same type can be omitted

> E,g The following packet trace is valid
> 1. Status noteOn for channel 0 `0x90`
> 2. note 0 `0x00`
> 3. velocity 1 `0x01`
> 4. note 1 `0x01`
> 5. velocity 1 `0x01`
> 6. ...
>
> Equivalent without omitting
> 1. Status noteOn for channel 0 `0x90`
> 2. note 0 `0x00`
> 3. velocity 1 `0x01`
> 4. Status noteOn for channel 0 `0x90`
> 5. note 1 `0x01`
> 7. velocity 1 `0x01`
> 8. ...

Receiving a [System common message](#system-common-messages) clears the running status

### Status has precedence

If a new status message comes immediately after a status message or after data1 when data2 is expected, the previous status is discarded.

### System Messages

`sss=111` i.e. status `0xFn` is for system messages.

`0xF0-F7` is for [System Common Messages](#system-common-messages).

`0xF8-FF` is for [System Real-Time Messages](#system-real-time-messages-top-priority).


#### System Common Messages

|  Byte |       Message      |                Data               |
|:-----:|:------------------:|:---------------------------------:|
| F0    | SysEx start        | any number of data bytes …        |
| F1    | MTC Quarter Frame  | 1                                 |
| F2    | Song Position      | 2 (14-bit, counted in 16th notes) |
| F3    | Song Select        | 1                                 |
| F6    | Tune Request       | 0                                 |
| F7    | EOX (end of SysEx) | 0                                 |
| F4 F5 | undefined: ignore  |                                   |

> Table generated by opus 5.5

#### System Real-Time Messages (top priority)

They have priority over any other messages. They could appear when expecting a data packet. This should **not** discard the status.

|     Byte     |                                                 Message                                                 |
|:------------:|:-------------------------------------------------------------------------------------------------------:|
| F8           | Timing Clock: 24 per quarter note                                                                       |
| FA / FB / FC | Start / Continue / Stop                                                                                 |
| FE           | Active Sensing: once a sender starts this, a 300 ms gap means the connection died, so silence all notes |
| FF           | System Reset                                                                                            |
| F9 FD        | undefined: ignore                                                                                       |

> Table generated by opus 5.5

### What our implementation does

For our use case we just need note on and note off.

We receive a status 0x90 (noteOn). Then first packet received (data1) is the note being held. The second packet (data2) is the velocity. We will not use velocity in our implementation.
- With one catch
  - When sending noteOn along with velocity 0. It should act as note Off.

Since it works by on and off events, it means we need to keep track of which keys have been set to on.
> `midiTop` provide an output `held: UInt(128.W)` for this
>
> ```scala
>  when(isOn) {held(note) := true.B}
>  when(isOff) {held(note) := false.B}
> ```

We drop system messages
- [System common messages](#system-common-messages) set status to 0
  - Implying a sort of idle state
- [System Real-Time Messages](#system-real-time-messages-top-priority) are ignored gracefully


## Polyphony

The midi implementation technically allows all keys to be played at the same time.

We can only play one frequency at a time per voice module. Therefore it scales every time we want to be able to play multiple keys at once (polyphony).

Therefore we need to set a cap on how many of the held midi notes should be taken into consideration.

We do this by
- Having `polyphonyCount` in `Env.scala`
  - `polyphonyCount` will be referred to as `n`
- Going through `midi.held`
- Count up when we meet a 1
- Stop when no more 1s are present in held
  - Or `count==n`
- Output
  - `Vec(n, UInt)` corresponding to Midi Value of held notes
  - `Vec(n, Bool)` temperature coded for which of the `n` notes are active


## Testing

The commands for all tests and individual groups are under
[Run tests](#run-tests).

**Configuration loading**

Checks that settings load correctly, invalid values are rejected and the older
MVP's configured note bank works.

**Oscillator waveforms**

Checks that all four waveforms produce the expected output and respond
correctly to pitch changes and reset.

**MIDI input**

Checks that MIDI messages are decoded correctly and that held notes update
when keys are pressed or released.

**ADSR envelopes**

Checks the attack, decay, sustain and release stages, including that notes
fade out correctly after release.

**PWM mixing**

Checks that multiple voices mix correctly and that different sample levels
produce the expected PWM duty cycle.

# Software Modeling

The "Golden Model" of our synth system is split into two distinct parts,
the hardware simulation from Scala, and the software sound generation and analysis in python.

## Scala Simulation
Our simulation starts by collecting output directly from the oscillators and compiling it into a
list. That list of signal amplitudes is then written to a file so it can be accessed later by the python
program running the analysis. The simulation program then runs the python script, and uses its output to
determine whether the test was a success or not.

## Analysis In Python
The python program is where most of the meat of the testing and analysis goes on. It uses both
numpy and scipy to do analysis and signal generation, and has several different command line arguments
that either scala or a developer can call on to alter the behavior of the script. It takes
in the clock speed of the current simulation to determine the sampling frequency for proper FFT calibration
and signal generation. It also takes the waveform and frequency currently being tested, so the script
knows the right inputs to generate a known correct signal to compare against.
The location of the data file with the information about the simulated signal is hard-coded, so it is not
necessary to have that as a command line argument

### Signal Generation
All signals except the sine wave generated by the python script are generated with `scipy.signal`[^scipySignal].
The specific methods used to generate each signal can be seen in the table below. 

|  Signal  |      Method     |
|:-----:|:------------------:|
| sine    | `numpy.sin` [^npSine]    |       
| square    | `scipy.signal.square`  |
| triangle    | `scipy.signal.sawtooth` |
| sawtooth    | `scipy.signal.sawtooth` |

> [!note]
> Since the triangle and sawtooth waves are so similar, they can be generated with the same function.
> The only change required is to pass the `width=0.5` argument to the triangle wave.

### FFT
The FFT of each signal is computed using the `numpy.ftt.rfft`[^npFFT]. This is a numpy function specifically
designed to take the FFT of an entirely real signal, and would discard any complex parts. Luckily, our
signal is fully real and this is not something we have to worry about. Optionally, we compute the frequency spectrum
of this FFT to be used if the user wants to plot the ffts with the `-g` flag. This is mostly for debugging purposes.
The FFT is then normalized to be between 0 and 1. This makes comparison easier in the next step. We also optionally
use `scipy.signal.find_peaks` to locate the indexes of the local maxima above a certain height. This is also used
mainly for debugging, and can also be toggled and printed with the `-g` flag.

### Comparison
To compare the two computed FFTs, we simply subtract them. Then, if any values in the signal are above an error margin
of 0.05, we flag the signal as being incorrect, and use the exit code of the program to indicate success or failure. 
Scala can then read this exit code and use it to indicate the success or failure of the test as a whole. 


# Discussion

## Original Design Proposal
### Different Voices
We successfully implemented different oscillator types (sine, square, sawtooth, triangle) as separate classes that extend a base oscillator class. Each oscillator type generates its respective waveform based on the phase accumulator and the specified amplitude and sample width. The oscillators can be instantiated and used in a synthesizer module to produce audio signals.
### Configurable Voices and Envelope Presets
We specified that the number of voices, voice types, and individual ADSR values will be read from a config file. This was implemented via an Env object that reads the config file and generates the appropriate number of voices with their respective parameters during elaboration. The voices can be configured to use different oscillator types and ADSR envelope settings based on the provided configuration.
### Selective Voice Generation
Unused voice types are not generated, and different config files can be supplied to change the number of voices, voice types, and individual ADSR values. As a true hardware generator, the synthesizer can be configured to generate only the necessary hardware for the specified voices and their parameters, optimizing resource usage on the FPGA.
### Presets Mapping
The presets can be mapped to switches, allowing the user to select different envelope settings by toggling the switches. This is constrained by the size of the FPGA board since different presets will require different amounts of hardware resources. The synthesizer can be designed to accommodate a limited number of presets based on the available resources, and the user can select from the available presets using the switches on the FPGA board.
### Golden Model Error
When designing the golden model, we chose 0.05 for the maximum error a sound could have before being declared a failure. During most of our testing, the maximum deviation we see is around 0.012 for the square, sawtooth, and triangle oscillator types. However, when using the sine oscillator, it comes to a maximum error of ~0.035. We believe this is because of the optimizations we made to make the testing process faster for the sine oscillator. We had to decrease the maximum wave table depth from 1024 items to 32 items, significantly decreasing the accuracy of our sine oscillator. However, this is just for the testing, and when generating verilog files to be synthesized, we use the wavetable depth of 1024 as before. 


## Hardware Utilization

From synthesizing the `generated/bass.sv` onto Nexys4 DDR.

| Resource | Utilization | Available | Utilization % |
| -------- | ----------- | --------- | ------------- |
| LUT      | 5043        | 63400     | 7.95          |
| FF       | 1211        | 126800    | 0.96          |
| BRAM     | 5.5         | 135       | 4.07          |
| DSP      | 16          | 240       | 6.67          |
| IO       | 27          | 210       | 12.86         |
| BUFG     | 2           | 32        | 6.25          |
| MMCM     | 1           | 6         | 16.67         |



## Future prospects

### Desired Fixes

- Some keys makes the speaker pop
  - ![alt text](docs/speakerPop.png)
  - Start and stop peaks can be seen
- Constant hum when connected
  - Probably because it is a closed circuit
    - pc->usb->fpga->aux->pc

### Desired Features

- Multi channel support
  - E.g.
    - different config values for different channels
    - Knobs working
- Velocity support
- Use without PC
  - Flash implementation onto FPGA
  - Have a battery
  - Connect MIDI Usb to PMOD
  - Built into its own little synth maybe?

## Acknowledgements

UartRx from the [ip-contributions](https://github.com/freechipsproject/ip-contributions/blob/master/src/main/scala/chisel/lib/uart/Uart.scala) has been copied into `UartRx.scala`
- ip-contributions/latest is version 5.0.0
- ip-contributions follows template from https://unlicensed.org

## AI Acknowledgements

Copilot in VSCode was used intermittently to auto-complete code.

Claude Opus was used to create the `SevenSeg` functionality

Claude Sonnet was used to create the `VerilogGen` object

Claude Opus was used to research Midi
- Teaching how it works
- Which things to be aware of

Claude Opus has made `build_all.tcl` for generating bitstream of all generated files.

# Sources

[^nexys4Manual]: https://digilent.com/reference/programmable-logic/nexys-4-ddr/reference-manual
[^nexys4Pwm]: https://digilent.com/reference/programmable-logic/nexys-4-ddr/reference-manual#pulse-width_modulation
[^envelopeImg]: https://commons.wikimedia.org/wiki/File:ADSR_v2.svg
[^midiSpec]: https://drive.google.com/file/d/1ewRrvMEFRPlKon6nfSCxqnTMEu70sz0c/view 
[^scipySignal]: https://docs.scipy.org/doc/scipy/reference/signal.html
[^npSine]: https://numpy.org/doc/stable/reference/generated/numpy.sin.html
[^npFFT]: https://numpy.org/doc/stable/reference/generated/numpy.fft.rfft.html
