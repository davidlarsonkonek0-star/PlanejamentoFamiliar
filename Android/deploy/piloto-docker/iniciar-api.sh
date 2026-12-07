#!/bin/sh
set -eu

tentativa=1
until dotnet BackendApi.dll --migrate-only; do
  if [ "$tentativa" -ge 15 ]; then
    exit 1
  fi
  tentativa=$((tentativa + 1))
  sleep 3
done

exec dotnet BackendApi.dll
