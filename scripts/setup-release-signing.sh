#!/usr/bin/env bash
# Creates the permanent release signing key for Fold Counter and stores it as the four GitHub Actions
# secrets the release workflow needs. Run it once, from inside a clone of the repository.
#
#   scripts/setup-release-signing.sh              # create the key and upload the secrets (needs `gh auth login`)
#   scripts/setup-release-signing.sh --no-upload  # only create the key; add the secrets by hand
#
# Needs: keytool (comes with any JDK or Android Studio), and for upload the GitHub CLI (`gh`).
#
# KEEP THE KEY SAFE. Every future update must be signed with this same key; if it is lost, existing
# installs can't be updated (users would have to uninstall, losing their fold history).
set -euo pipefail

upload=true
if [ "${1:-}" = "--no-upload" ]; then upload=false; fi

keystore="foldcounter-release.jks"
password_file="foldcounter-release-password.txt"
alias="foldcounter"

command -v keytool >/dev/null || { echo "keytool not found: install a JDK (or use the one bundled with Android Studio)." >&2; exit 1; }
if $upload; then
    command -v gh >/dev/null || { echo "GitHub CLI (gh) not found. Install it, or rerun with --no-upload." >&2; exit 1; }
    gh auth status >/dev/null 2>&1 || { echo "Run 'gh auth login' first, or rerun with --no-upload." >&2; exit 1; }
fi
if [ -e "$keystore" ]; then
    echo "$keystore already exists. Refusing to overwrite a signing key." >&2
    exit 1
fi

umask 077
password=$(LC_ALL=C tr -dc 'A-Za-z0-9' < /dev/urandom | head -c 32 || true)

keytool -genkeypair -noprompt \
    -keystore "$keystore" -storetype PKCS12 \
    -alias "$alias" -keyalg RSA -keysize 4096 -validity 36500 \
    -dname "CN=Fold Counter" \
    -storepass "$password" -keypass "$password" > /dev/null

printf 'keystore: %s\nalias: %s\npassword: %s\n' "$keystore" "$alias" "$password" > "$password_file"
keystore_b64=$(base64 < "$keystore" | tr -d '\n')

if $upload; then
    printf '%s' "$keystore_b64" | gh secret set RELEASE_KEYSTORE_BASE64
    printf '%s' "$password" | gh secret set RELEASE_KEYSTORE_PASSWORD
    printf '%s' "$alias" | gh secret set RELEASE_KEY_ALIAS
    printf '%s' "$password" | gh secret set RELEASE_KEY_PASSWORD
    echo "Uploaded the four RELEASE_* secrets to GitHub."
    echo "Next: GitHub > Actions > Release > Run workflow (or push a new version to main)."
else
    b64_file="foldcounter-release.jks.base64.txt"
    printf '%s' "$keystore_b64" > "$b64_file"
    cat <<EOF
Created the key. Add these four secrets in GitHub > Settings > Secrets and variables > Actions:
  RELEASE_KEYSTORE_BASE64   = the contents of $b64_file
  RELEASE_KEYSTORE_PASSWORD = the password in $password_file
  RELEASE_KEY_ALIAS         = $alias
  RELEASE_KEY_PASSWORD      = the password in $password_file
Delete $b64_file once the secret is saved.
EOF
fi

cat <<EOF

Back up $keystore and $password_file somewhere safe (a password manager, for example),
then remove them from this folder. Never commit them.
EOF
