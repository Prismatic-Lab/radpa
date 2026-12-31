#!/bin/sh
# Host-JVM unit tests for the pure-logic package com.sivr.radpa.core
set -e
cd $(dirname $0)/..
J=${JAVA_HOME:-/workspace/work/android/jdk}/bin
rm -rf build/test && mkdir -p build/test
$J/javac -encoding UTF-8 -d build/test src/com/sivr/radpa/core/*.java test/CoreTest.java test/Phase2Test.java test/Phase3Test.java
$J/java -cp build/test CoreTest
$J/java -cp build/test Phase2Test
$J/java -cp build/test Phase3Test
