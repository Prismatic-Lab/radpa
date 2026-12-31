#!/bin/sh
# Headless visual QA: renders Radpa's real custom Views/drawables in all four palettes via an AWT-backed android.graphics shim.
# Output: tools/render/out/s1-*.png, s2-*.png (not part of the APK).
set -e
cd $(dirname $0)
J=${TOOLS:-/workspace/work/android}/jdk/bin; R=../../src/com/sivr/radpa
rm -rf cls out && mkdir -p cls out
$J/javac -encoding UTF-8 -nowarn -d cls $(find shim -name '*.java') $R/core/*.java $(for f in T Icons Chamfer ContourDrawable ContourRule DialogBg BottomNav Readout Segmented Toggle Progress ElevChart CompassView AltLadder SunArcView BarChart WeatherChart DifficultyView Slider IconView HoldButton; do echo $R/ui/$f.java; done) harness/Harness.java
$J/java -Djava.awt.headless=true -cp cls Harness out
