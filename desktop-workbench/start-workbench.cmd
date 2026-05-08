@echo off
setlocal
set ELECTRON_RUN_AS_NODE=
for %%I in ("%~dp0dist\win-unpacked\Campus Trade *.exe") do start "" "%%~fI"
