#!/usr/bin/env bash
set -u
cd "$(dirname "$0")/.."
check_error() {
  label="$1"
  shift
  if ./run.sh "$@" >/dev/null 2>&1; then
    echo "[FAIL] $label: ожидался код ошибки 2"
    exit 1
  else
    code=$?
    if [ "$code" -eq 2 ]; then
      echo "[OK] $label"
    else
      echo "[FAIL] $label: код завершения $code"
      exit 1
    fi
  fi
}
check_error "пропущено имя пакета" --repository https://example.org
check_error "неверное имя" --package "bad name" --repository https://example.org
check_error "пропущен URL" --package A
check_error "неверный URL" --package A --repository invalid-url
check_error "пропущен путь" --package A --test
check_error "файл отсутствует" --package A --test --repo-file missing.txt
check_error "флаг со значением" --package A --test true --repo-file test-repo/graph.txt
check_error "недопустимое имя SVG" --package A --test --repo-file test-repo/graph.txt --output graph.png
check_error "неизвестный параметр" --package A --unknown
