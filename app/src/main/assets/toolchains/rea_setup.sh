#!/usr/bin/env bash
set -e
step() { echo "##STEP $1/4 $2"; }

step 1 "Installing build tools & CA certificates"
export DEBIAN_FRONTEND=noninteractive
mkdir -p /etc/apt/apt.conf.d
printf 'APT::Sandbox::User "root";\nAcquire::Retries "3";\n' > /etc/apt/apt.conf.d/99kobrix-proot
apt-get update -qq
apt-get install -y -qq --no-install-recommends ca-certificates curl tar gzip xz-utils python3 git

step 2 "Installing Node.js 24 LTS ARM64 (required by REA)"
NODE_TGZ=$(curl -fsSL --retry 3 "https://nodejs.org/dist/latest-v24.x/SHASUMS256.txt" \
  | grep -Eo 'node-v24\.[0-9]+\.[0-9]+-linux-arm64\.tar\.gz' | head -n1 || true)
if [ -z "$NODE_TGZ" ]; then
  NODE_TGZ="node-v24.24.0-linux-arm64.tar.gz"
fi
mkdir -p /opt/node /usr/local/bin
curl -fsSL --retry 3 -o /tmp/node24.tar.gz "https://nodejs.org/dist/latest-v24.x/${NODE_TGZ}"
rm -rf /opt/node/*
tar -xzf /tmp/node24.tar.gz --strip-components=1 -C /opt/node
rm -f /tmp/node24.tar.gz
ln -sf /opt/node/bin/node /usr/local/bin/node
ln -sf /opt/node/bin/npm /usr/local/bin/npm
ln -sf /opt/node/bin/npx /usr/local/bin/npx
export PATH="/opt/node/bin:/usr/local/bin:${PATH}"

step 3 "Installing rea-agents MCP & CLI via npm"
mkdir -p /opt/rea-npm
npm install --prefix /opt/rea-npm rea-agents --no-audit --no-fund --unsafe-perm --loglevel=error
if [ -x /opt/rea-npm/node_modules/.bin/rea ]; then
  ln -sf /opt/rea-npm/node_modules/.bin/rea /usr/local/bin/rea
  ln -sf /opt/rea-npm/node_modules/.bin/rea-agents /usr/local/bin/rea-agents 2>/dev/null || true
else
  echo "##FAIL rea binary missing after npm install"
  exit 1
fi

step 4 "Verifying REA & Node.js runtime"
echo "node $(node -v) | rea $(rea --version 2>/dev/null || echo installed)"
echo "##DONE"
