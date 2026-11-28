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
    - [Synthesis tool](#synthesis-tool)
    - [Python](#python)
    - [Venv](#venv)
  - [Requirements](#requirements)
  - [How to Run](#how-to-run)
  - [File Structure](#file-structure)
- [Using the Synthesizer](#using-the-synthesizer)
  - [Configuration](#configuration)
- [Implementation](#implementation)
  - [Schematic](#schematic)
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
- [Discussion](#discussion)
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
| ADSR Envelope   | Envelope  | Describing volume over time. Measured in ms. Attack, Decay, Sustain, Release. ![alt text](docs/adsr_envelope.png)[^envelopeImg]           |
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
4. Run
```

```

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

<!-- LUBABA PUT Synthesizer configuration HERE -->

# Implementation

## Schematic

![image](docs/hierarchy.drawio.svg)

## Nexys DDR4 Audio Output Specs

-  Pin A11 is connected to AUD_PWM, which is the input to an analog low-pass filter[^nexys4Pwm]
![plot of filtering strength in proportion to frequency of a low-pass filter](docs/ddr4_output_filtering.png)
[^nexys4Pwm]


> [!CAUTION]
> Input should be low impedance `Z` for logic `1`. For logic `0` output should not be driven.
> [^nexys4Pwm]

> [!NOTE]
> `AUD_SD` must be connected to logic `1` for enabled audio.

> [!WARNING]
> Precautions ignored in the following example
> 
> i.e. we set AUD_PWM high and ignore AUD_SD

Generating a signal is simple
- Connect output to a PWM generator
  - setting duty cycle to what frequency we want to produce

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

Midi is a standard for musical interfaces.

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

Receiving a [System common messages](#system-common-messages) clears the running status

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
