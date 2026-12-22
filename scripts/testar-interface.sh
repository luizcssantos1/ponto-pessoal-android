#!/usr/bin/env bash
set -euo pipefail
gradle --no-daemon --stacktrace connectedDebugAndroidTest
mkdir -p store-captures
for image in 01-hoje 02-historico 03-ajustes 04-calendario; do
  adb exec-out run-as br.com.pontopessoal.debug cat "files/$image.png" > "store-captures/$image.png"
  test -s "store-captures/$image.png"
done
