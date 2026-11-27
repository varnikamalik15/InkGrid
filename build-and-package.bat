@echo off
setlocal enabledelayedexpansion

echo === 1. Cleaning previous build artifacts ===
if exist out rmdir /s /q out
if exist dist rmdir /s /q dist
if exist installer rmdir /s /q installer
mkdir out
mkdir dist
mkdir assets 2>nul

echo === 2. Compiling InkGrid Java sources ===
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -d out @sources.txt
if errorlevel 1 (
    del sources.txt
    echo Compilation failed!
    exit /b 1
)
del sources.txt

echo === 3. Generating custom InkGrid.png and InkGrid.ico ===
java -cp out com.inkgrid.util.IconExporter assets
if errorlevel 1 (
    echo Icon export failed!
    exit /b 1
)

echo === 4. Creating runnable InkGrid.jar ===
jar --create --file dist\InkGrid.jar --main-class com.inkgrid.Main -C out .
if errorlevel 1 (
    echo JAR creation failed!
    exit /b 1
)

echo === 5. Packaging Windows .exe Installer via jpackage ===
jpackage ^
  --type exe ^
  --name "InkGrid" ^
  --app-version "1.0.0" ^
  --vendor "InkGrid Project" ^
  --description "LAN Collaborative Whiteboard" ^
  --input dist ^
  --main-jar InkGrid.jar ^
  --main-class com.inkgrid.Main ^
  --icon assets\InkGrid.ico ^
  --win-dir-chooser ^
  --win-menu ^
  --win-shortcut ^
  --dest installer

if errorlevel 1 (
    echo.
    echo [NOTE] jpackage --type exe requires WiX Toolset (v3 or v4+) on PATH.
    echo Trying fallback: jpackage --type app-image (standalone portable .exe folder)...
    jpackage ^
      --type app-image ^
      --name "InkGrid" ^
      --app-version "1.0.0" ^
      --input dist ^
      --main-jar InkGrid.jar ^
      --main-class com.inkgrid.Main ^
      --icon assets\InkGrid.ico ^
      --dest installer
)

echo.
echo Build complete! Check the "installer" folder.
endlocal
