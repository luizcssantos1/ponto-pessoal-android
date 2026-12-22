#!/usr/bin/env bash
set -euo pipefail
umask 077
keydir="${1:-$HOME/.ponto-pessoal-signing}"
mkdir -p "$keydir"
chmod 700 "$keydir"
[[ ! -e "$keydir/ponto-pessoal.jks" && ! -e "$keydir/keystore.base64" ]] || { echo 'Chave já existente; não sobrescreva sua chave de atualização.' >&2; exit 1; }
keytool -genkeypair -storetype JKS -keystore "$keydir/ponto-pessoal.jks" -alias ponto-pessoal -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Ponto Pessoal'
base64 < "$keydir/ponto-pessoal.jks" | tr -d '\n' > "$keydir/keystore.base64"
printf '\nChave criada em %s. Guarde-a fora do Git e configure os quatro secrets.\n' "$keydir"
