#!/usr/bin/env bash
# Makes the release signing key in a folder OUTSIDE this repo, so it can never be
# committed. app/build.gradle.kts reads signing.properties from the same folder.
#   bash tools/make-release-key.sh
set -euo pipefail
umask 077

DIR="${HABIT_KEY_DIR:-$HOME/HabitTracker-release-key}"
KEY="$DIR/habit-tracker-release.jks"
PROPS="$DIR/signing.properties"
ALIAS="habit-tracker"

command -v keytool >/dev/null || { echo "keytool was not found. Install a Java JDK first."; exit 1; }
if [ -e "$KEY" ] || [ -e "$PROPS" ]; then
  echo "A release key already exists in $DIR. Nothing was changed."
  exit 1
fi

echo "Choose a password for the new release key."
echo "Save it in your password manager first. It stays invisible while you type."
while true; do
  read -rsp "Password (12 or more characters): " PASS; echo
  if [ "${#PASS}" -lt 12 ]; then echo "Too short, try again."; continue; fi
  if LC_ALL=C grep -q '[^!-~]' <<<"$PASS"; then
    echo "Use only plain letters, numbers and symbols, without spaces."; continue
  fi
  read -rsp "Type it again: " AGAIN; echo
  [ "$PASS" = "$AGAIN" ] && break
  echo "They don't match, try again."
done

mkdir -p "$DIR"
export HABIT_KEY_PASS="$PASS"
keytool -genkeypair -alias "$ALIAS" -keyalg RSA -keysize 4096 -validity 18250 \
  -storetype PKCS12 -keystore "$KEY" -dname "CN=Habit Tracker" \
  -storepass:env HABIT_KEY_PASS >/dev/null 2>&1 || { echo "Making the key failed."; exit 1; }

# Backslashes are special in .properties files.
ESCAPED="${PASS//\\/\\\\}"
cat > "$PROPS" <<PROPS_END
storeFile=habit-tracker-release.jks
storePassword=$ESCAPED
keyAlias=$ALIAS
keyPassword=$ESCAPED
PROPS_END

echo
echo "Done. Your new release key is in: $DIR"
keytool -list -v -keystore "$KEY" -storepass:env HABIT_KEY_PASS 2>/dev/null | grep -E 'SHA1:|SHA256:'
unset HABIT_KEY_PASS PASS AGAIN ESCAPED
echo
echo "Now copy that whole folder to a USB stick. signing.properties contains the"
echo "password, so never upload the folder or send it to anyone."
