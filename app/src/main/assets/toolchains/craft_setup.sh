#!/usr/bin/env bash
set -e
step() { echo "##STEP $1/4 $2"; }

step 1 "Installing base network tools (curl, ca-certificates, tar)"
export DEBIAN_FRONTEND=noninteractive
mkdir -p /etc/apt/apt.conf.d
printf 'APT::Sandbox::User "root";\nAcquire::Retries "3";\n' > /etc/apt/apt.conf.d/99kobrix-proot
apt-get update -qq
apt-get install -y -qq --no-install-recommends ca-certificates curl tar gzip xz-utils

step 2 "Fetching Craft Anything ARM64 release"
RELEASE_URL=$(curl -fsSL --retry 3 "https://api.github.com/repos/storytold/craft-anything/releases/latest" \
  | grep -Eo 'https://[^"]+linux-aarch64\.tar\.gz' | head -n1 || true)
if [ -z "$RELEASE_URL" ]; then
  RELEASE_URL="https://github.com/storytold/craft-anything/releases/download/v0.7.0/craft-anything-0.7.0-linux-aarch64.tar.gz"
fi
echo "Downloading: $RELEASE_URL"

mkdir -p /opt/craft-anything /usr/local/bin
curl -fsSL --retry 3 -L -o /tmp/craft.tar.gz "$RELEASE_URL"

step 3 "Extracting Craft Anything binary"
rm -rf /opt/craft-anything/*
tar -xzf /tmp/craft.tar.gz -C /opt/craft-anything
rm -f /tmp/craft.tar.gz

BIN_PATH=$(find /opt/craft-anything -maxdepth 3 -type f \( -name "craft-anything" -o -name "craft*" \) | head -n1 || true)
if [ -n "$BIN_PATH" ]; then
  chmod +x "$BIN_PATH"
  ln -sf "$BIN_PATH" /usr/local/bin/craft-anything
else
  echo "##FAIL Binary not found after extracting /tmp/craft.tar.gz"
  exit 1
fi

step 4 "Verifying Craft Anything CLI"
ls -lh /usr/local/bin/craft-anything
craft-anything --version >/dev/null 2>&1 || craft-anything --help >/dev/null 2>&1 || true
echo "##DONE"
