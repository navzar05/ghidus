#!/usr/bin/env bash
# Creates the permanent signing key for Ghiduș, outside the project folder.
# Usage: tools/make-signing-key.sh [folder]   (default: ~/ghidus-key)
set -euo pipefail
umask 077
dir="${1:-$HOME/ghidus-key}"
key="$dir/ghidus.jks"
if [[ -e "$key" ]]; then
  echo "Cheia există deja: $key. Nu am schimbat nimic."
  exit 1
fi
command -v keytool >/dev/null || { echo "Lipsește keytool (vine cu Java)."; exit 1; }

read -rsp "Alege o parolă (minimum 12 caractere): " KEY_PASS; echo
read -rsp "Scrie parola din nou: " again; echo
[[ "$KEY_PASS" == "$again" ]] || { echo "Parolele nu se potrivesc."; exit 1; }
(( ${#KEY_PASS} >= 12 )) || { echo "Parola e prea scurtă."; exit 1; }
export KEY_PASS

mkdir -p "$dir"
keytool -genkeypair -keystore "$key" -storetype PKCS12 -alias ghidus \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Ghidus" \
  -storepass:env KEY_PASS -keypass:env KEY_PASS
base64 -w0 "$key" > "$dir/KEYSTORE_BASE64.txt"

echo
echo "Gata. Cheia: $key"
echo "Textul pentru secretul KEYSTORE_BASE64: $dir/KEYSTORE_BASE64.txt"
echo "Fă o copie de rezervă a cheii și a parolei. Nu le pune în git."
