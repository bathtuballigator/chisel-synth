# Group 12 - Parameterizable Live Controlled Synthesizer
> we are group 13 on learn

## Contributors

- Lubaba Fairuz (s235484)
- Nafissatou Wassa (s235477)
- Zyra Martin (s241487)
- Rose Timlin (s260105)
- Lasse Nørbjerg (253860)


## Description
This project will use chisel generators, combined with a human-writeable config file
- to generate a customizable synthesizer on an FPGA board

The synthesizer will have a maximum of 3 voices. Which can be:
1. sine
2. square
3. sawtooth
4. triangle
  
The user can also define an envelope (Attack, Decay, Sustain, and Release parameters) for each voice.

The synthesizer can receive MIDI notes through UART.

It can be played live with a MIDI controller by connecting the FPGA to a computer that is forwarding the MIDI notes to the FPGA.

## Setup

![image](docs/setup.drawio.svg)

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
    - [Verilator](#verilator)
    - [Synthesis tool](#synthesis-tool)
    - [Python](#python)
    - [Venv](#venv)
  - [Requirements](#requirements)
  - [File Structure](#file-structure)
- [Using the Synthesizer](#using-the-synthesizer)
  - [Configuration](#configuration)
  - [Running the project](#running-the-project)
    - [Environment setup](#environment-setup)
    - [Check the settings](#check-the-settings)
    - [Generate the hardware](#generate-the-hardware)
    - [Start MIDI input](#start-midi-input)
    - [Run tests](#run-tests)
- [Implementation](#implementation)
  - [Design decisions](#design-decisions)
  - [Schematic](#schematic)
  - [Nexys DDR4 Audio Output Specs](#nexys-ddr4-audio-output-specs)
  - [Testing](#testing)
- [Discussion](#discussion)
  - [Future prospects](#future-prospects)
    - [Desired Fixes](#desired-fixes)
    - [Desired Features](#desired-features)
  - [AI Acknowledgements](#ai-acknowledgements)
- [Sources](#sources)

=======================

## Glossary

| Term            | Alias     | Description                                                                                                                               |
| --------------- | --------- | ----------------------------------------------------------------------------------------------------------------------------------------- |
| Config file     | .env file | A file configuring the synthesizer. Voice types and Envelope                                                                              |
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

### Verilator

The test with `svsim` needs Verilator installed.
See Verilator installation instructions [here](https://verilator.org/guide/latest/install.html).

### Synthesis tool
We used [Vivado 2025-1](https://www.amd.com/en/support/downloads/adaptive-socs-and-fpgas/development-tools/2025-1.html)

### Python

[python download](https://www.python.org/downloads/)
Python 3.11 has been used for this project.

### Venv

A Python virtual environment is used for the MIDI forwarding script.
The commands to create it and install the requirements are under
[Environment setup](#environment-setup).

## Requirements

- [Dependencies](#dependencies) have been setup
- [Nexys4 DDR FPGA board](https://digilent.com/reference/programmable-logic/nexys-4-ddr/reference-manual)
- Midi Keyboard (optional)
- Aux cable

## File Structure

`.xdc` files are saved in `xdc_files/`. In case inputs change between branches etc. we want to keep them fairly tied to a feature.

The generated system verilog files are in `generated/`

The rest is typical chisel file structure

>  ```
> my-project/
> ├── build.sbt
> ├── project/
> │   └── build.properties
> ├── src/
> │   ├── main/
> │   │   └── scala/
> │   │       └── mypackage/      # all lowercase, no underscores
> │   │           ├── MyTop.scala # UpperCamelCase, matches top-level class
> │   │           ├── MyModule.scala
> │   │           └── MyBundle.scala
> │   └── test/
> │       └── scala/
> │           └── mypackage/          # mirrors main package structure
> │               ├── MyTopSpec.scala
> │               └── MyModuleSpec.scala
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

| Setting | Values | Default |
| --- | --- | --- |
| `AMOUNT_FREQ` | 1-16 notes for the switch-based MVP | `16` |
| `ROOT_MIDI_NOTE` | First MVP note, 0-127 (`60` = C4, `69` = A4) | `69` |
| `VOICE_COUNT` | 1-3 voices | `1` |
| `VOICE_n_TYPE` | `square`, `sine`, `sawtooth` or `triangle` | `square` |
| `VOICE_n_ENVELOPE_ENABLED` | `true` for ADSR, `false` to turn it off | `false` |
| `VOICE_n_ATTACK_MS` | Attack time in whole ms, 0 or higher | `10` |
| `VOICE_n_DECAY_MS` | Decay time in whole ms, 0 or higher | `100` |
| `VOICE_n_SUSTAIN` | Sustain level, 0-1 | `0.7` |
| `VOICE_n_RELEASE_MS` | Release time in whole ms, 0 or higher | `200` |

Defaults are used when a setting is left out. `AMOUNT_FREQ` and `ROOT_MIDI_NOTE`
are kept for the older switch-based MVP. The MIDI synth uses the notes received
over UART. For the MVP, `ROOT_MIDI_NOTE + AMOUNT_FREQ - 1` must not exceed 127.

To add another voice, we would have to increase `VOICE_COUNT` and add the same settings with
`VOICE_1_` and use `VOICE_2_` for a third voice. Replace `n` in the table with
the voice number, starting at `0`.

## Running the project

Run the commands below from the root of the project, where `build.sbt` is located.

### Environment setup

Create a Python environment for the MIDI forwarding script:

```sh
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

With the environment activated, install the requirements:

```sh
pip install -r ./scripts/requirements.txt
```

### Check the settings

After editing `synth.env`, check the values that will be used:

```sh
sbt "runMain ShowSynthConfig"
```

### Generate the hardware

```sh
sbt "runMain Nexys4Gen"
```

The SystemVerilog is written to `generated/<feature>.sv`. Here, `<feature>`
stands for the output name chosen in the generator. Use the actual output path
printed in the terminal.

In Vivado, we can then use:

- Design source: the generated `generated/<feature>.sv` file
- Constraints: the matching XDC file from `xdc_files/`
- Top module: `Nexys4Wrapper`

The XDC must match the selected design and its ports. Run synthesis,
implementation and Generate Bitstream, then program the FPGA.

After changing the config we can then regenerate the hardware, rebuild the bitstream
in Vivado and program the FPGA.

### Start MIDI input

Set `SERIAL_PORT` in `scripts/midi_forward.py` to the board's COM port.
The current UART rate is 115200 baud, which must match the FPGA.

With the Python environment activated:

```sh
python scripts/midi_forward.py
```

The script supports a MIDI controller, PC keystrokes and MIDI file playback.
`F1` toggles playback of the selected `MIDI_FILE`, and `F2` switches between
the controller and PC keyboard. Use `Esc` or `Ctrl+C` to stop.

### Run tests

Run all tests:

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

## Design decisions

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

# Discussion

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


## AI Acknowledgements
Copilot in VSCode was used intermittently to auto-complete code.


# Sources

[^nexys4Manual]: https://digilent.com/reference/programmable-logic/nexys-4-ddr/reference-manual
[^nexys4Pwm]: https://digilent.com/reference/programmable-logic/nexys-4-ddr/reference-manual#pulse-width_modulation
[^envelopeImg]: https://commons.wikimedia.org/wiki/File:ADSR_v2.svg
