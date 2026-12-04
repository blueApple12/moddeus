@echo off
rem Launch Minecraft 26.3 (dev build, JBR 25 hotswap) with Moddeus.
cd /d "%~dp0"
rem Agents never open a game window (Claude Code shells set CLAUDECODE): they use the hidden background game.
if defined CLAUDECODE (
  echo Agents never open a game window. Use the hidden background game: node tools\mc.mjs bg start
  exit /b 1
)
set "JAVA_HOME=%~dp0.tools\jbr"
rem One dev client at a time (same build dir): the player's game replaces a background game an agent left running.
node "%~dp0tools\mc.mjs" bg stop --quiet
rem Repair broken datapack files/references BEFORE the world loads (one bad file = whole world stuck in Safe Mode).
node "%~dp0tools\preflight.mjs"
rem Rejoins the most recently played world automatically (Minecraft quick play).
set "WORLD="
for /f "delims=" %%W in ('dir /b /ad /o-d "run\saves" 2^>nul') do if not defined WORLD set "WORLD=%%W"
if defined WORLD (
  call "%~dp0gradlew.bat" runClient --args="--quickPlaySingleplayer \"%WORLD%\""
) else (
  call "%~dp0gradlew.bat" runClient
)
