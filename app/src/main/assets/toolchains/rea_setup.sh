#!/bin/bash
# Kobrix Code: REA (rea-agents) one-click installer (https://github.com/morluto/rea)
set -e
D=/root/.kobrix
mkdir -p "$D"
echo "##STEP 1/4 Installing Node.js & base packages"
apt-get update && apt-get install -y --no-install-recommends ca-certificates curl xz-utils procps jq git python3

echo "##STEP 2/4 Installing Node.js 24 LTS"
ARCH=$(uname -m)
case "$ARCH" in
  aarch64|arm64) NARCH=linux-arm64 ;;
  x86_64|amd64)  NARCH=linux-x64 ;;
  *) echo "##FAIL Unsupported CPU: $ARCH"; exit 1 ;;
esac
TAR=$(curl -fsSL "https://nodejs.org/dist/latest-v24.x/SHASUMS256.txt" | grep "$NARCH.tar.xz" | head -n1 | awk '{print $2}')
curl -fL -o /tmp/node.tar.xz "https://nodejs.org/dist/latest-v24.x/$TAR"
mkdir -p /opt/node && tar -xJf /tmp/node.tar.xz -C /opt/node --strip-components=1
rm -f /tmp/node.tar.xz
export PATH=/opt/node/bin:/usr/local/bin:$PATH
ln -sfn /opt/node/bin/node /usr/local/bin/node
ln -sfn /opt/node/bin/npm /usr/local/bin/npm

echo "##STEP 3/4 Installing rea-agents globally"
npm install -g --prefix /opt/rea-npm rea-agents@latest --no-fund --no-audit
ln -sfn /opt/rea-npm/bin/rea /usr/local/bin/rea

echo "##STEP 4/4 Verifying REA"
rea --version > "$D/rea_ready"
echo "##DONE"
