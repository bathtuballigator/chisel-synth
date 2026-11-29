$names = 'drum','bass','synth','riser-bad'
New-Item -ItemType Directory -Force vivado/bitstreams | Out-Null
$names | ForEach-Object {
  Start-Process cmd -ArgumentList "/c vivado -mode batch -nojournal -log vivado/bitstreams/$_.log -source scripts/build_all.tcl -tclargs $_" -NoNewWindow -PassThru
} | Wait-Process
