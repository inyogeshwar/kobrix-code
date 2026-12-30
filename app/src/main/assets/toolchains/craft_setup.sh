#!/bin/bash
# Kobrix Code: Craft Anything one-click installer (https://github.com/storytold/craft-anything)
set -e
D=/root/.kobrix
mkdir -p "$D"
echo "##STEP 1/4 Updating apt & installing base dependencies"
apt-get update && apt-get install -y --no-install-recommends ca-certificates curl jq tar gzip python3 file

ARCH=$(uname -m)
case "$ARCH" in
  aarch64|arm64) AARCH=aarch64 ;;
  x86_64|amd64)  AARCH=x86_64 ;;
  *) echo "##FAIL Unsupported CPU: $ARCH"; exit 1 ;;
esac

echo "##STEP 2/4 Resolving latest Craft Anything release ($AARCH)"
URL=$(curl -fsSL https://api.github.com/repos/storytold/craft-anything/releases/latest \
  | python3 -c "import json,sys,re; r=json.load(sys.stdin); print(next((a['browser_download_url'] for a in r.get('assets',[]) if re.search(r'linux-$AARCH\.tar\.gz$',a['name'])),''))")
[ -n "$URL" ] || { echo "##FAIL No release found for linux-$AARCH"; exit 1; }

echo "##STEP 3/4 Downloading & extracting craft-anything-cli"
curl -fL -o /tmp/craft.tar.gz "$URL"
rm -rf /opt/craft-anything && mkdir -p /opt/craft-anything
tar -xzf /tmp/craft.tar.gz -C /opt/craft-anything
rm -f /tmp/craft.tar.gz
BIN=$(find /opt/craft-anything -type f -name 'craft-anything*' -perm -u+x | head -n1)
ln -sfn "$BIN" /usr/local/bin/craft-anything-cli

echo "##STEP 4/4 Verifying craft-anything-cli"
craft-anything-cli --version > "$D/craft_ready"
echo "##DONE"
