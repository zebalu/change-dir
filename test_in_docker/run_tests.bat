@echo off
setlocal

for %%I in ("%~dp0..") do set "REPO_ROOT=%%~fI"

echo === Building glibc test image ===
docker build -t jchdir-test-glibc -f "%~dp0Dockerfile.glibc" "%~dp0."
if errorlevel 1 exit /b 1

echo === Running tests in Linux glibc container ===
docker run --rm ^
  -v "%REPO_ROOT%:/workspace" ^
  -v jchdir-gradle-cache-glibc:/root/.gradle ^
  jchdir-test-glibc
if errorlevel 1 exit /b 1

echo === Building musl (Alpine) test image ===
docker build -t jchdir-test-musl -f "%~dp0Dockerfile.musl" "%~dp0."
if errorlevel 1 exit /b 1

echo === Running tests in Linux musl (Alpine) container ===
docker run --rm ^
  -v "%REPO_ROOT%:/workspace" ^
  -v jchdir-gradle-cache-musl:/root/.gradle ^
  jchdir-test-musl
if errorlevel 1 exit /b 1

echo === All Linux (glibc + musl) tests passed! ===
