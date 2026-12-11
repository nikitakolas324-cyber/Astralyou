#!/bin/bash
# Скачивает 27 внешних библиотек на точные версии из submodules.lock.
# В ZIP, скачанном с GitHub, эти папки пустые, а без них приложение не соберётся.
cd "$(dirname "$0")"
fail=0
while read -r sha path url; do
  [ -z "$sha" ] && continue
  if [ -n "$(ls -A "$path" 2>/dev/null)" ]; then echo "есть: $path"; continue; fi
  echo "качаю: $path"
  mkdir -p "$path"
  ( cd "$path" && git init -q && git remote add origin "$url" \
    && { git fetch -q --depth 1 origin "$sha" || git fetch -q origin; } \
    && git checkout -q "$sha" ) || { echo "ОШИБКА: $path"; fail=1; }
done < submodules.lock
exit $fail
