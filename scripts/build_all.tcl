# scripts/build_all.tcl
set part     xc7a100tcsg324-1
set top      Nexys4Wrapper
set repo     [file dirname [file dirname [file normalize [info script]]]]
set xdc      [file join $repo xdc_files Nexys4DDR_latest.xdc]
set out_root [file join $repo vivado bitstreams]

# Whitelist: only these get built (names in generated/ without .sv)
set whitelist {drum bass synth riser-bad}

# -tclargs overrides the whitelist (used to run builds in parallel)
if {$argc > 0} { set whitelist $argv }

set failed {}
foreach name $whitelist {
    set sv  [file join $repo generated $name.sv]
    set out [file join $out_root $name]
    file mkdir $out
    puts "=== $name ==="
    if {[catch {
        close_project -quiet
        read_verilog -sv $sv
        read_xdc $xdc
        synth_design -top $top -part $part -directive RuntimeOptimized
        opt_design   -directive RuntimeOptimized
        place_design -directive RuntimeOptimized
        route_design -directive RuntimeOptimized
        report_timing_summary -file [file join $out timing.rpt]
        write_bitstream -force [file join $out $name.bit]
    } err]} {
        puts "!!! $name failed: $err"
        lappend failed $name
    }
}
puts "Done. Failed: $failed"

