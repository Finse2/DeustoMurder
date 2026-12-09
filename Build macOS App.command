#!/bin/bash
cd "$(dirname "$0")" || exit 1
chmod +x scripts/*.sh
./scripts/package-macos.sh
result=$?
if [ "$result" -eq 0 ]; then echo 'Build finished successfully.'; else echo 'Build failed; see messages above.'; fi
printf '\nPress Return to close this window.\n'
read -r _
exit "$result"
