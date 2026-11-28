#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

echo "=== Building glibc test image ==="
docker build -t jchdir-test-glibc -f "${SCRIPT_DIR}/Dockerfile.glibc" "${SCRIPT_DIR}"

echo "=== Running tests in Linux glibc container ==="
docker run --rm \
  -v "${REPO_ROOT}:/workspace" \
  -v jchdir-gradle-cache-glibc:/root/.gradle \
  jchdir-test-glibc

echo "=== Building musl (Alpine) test image ==="
docker build -t jchdir-test-musl -f "${SCRIPT_DIR}/Dockerfile.musl" "${SCRIPT_DIR}"

echo "=== Running tests in Linux musl (Alpine) container ==="
docker run --rm \
  -v "${REPO_ROOT}:/workspace" \
  -v jchdir-gradle-cache-musl:/root/.gradle \
  jchdir-test-musl

echo "=== All Linux (glibc + musl) tests passed! ==="
