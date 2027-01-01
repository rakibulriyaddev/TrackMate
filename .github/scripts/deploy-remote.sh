#!/usr/bin/env bash
# Runs ON the production VM, sent there by .github/workflows/deploy.yml.
# Usage: deploy-remote.sh <version> <incoming dir holding api.zip and app.apk>
#
# Everything is checked before anything is changed. If the new API doesn't come up, the previous
# one is put back. This output is public (Actions logs of a public repo), so never print service
# logs or the env file here: look at those over SSH.
set -euo pipefail

version=$1
incoming=$2

# Overridable only so the script can be tested away from the VM.
api_dir=${API_DIR:-/home/ubuntu/trackmate-api}
env_file=${ENV_FILE:-/etc/trackmate-api.env}
site=${NGINX_SITE:-/etc/nginx/sites-available/trackmate-api}
downloads=${DOWNLOADS_DIR:-/var/www/trackmate-downloads}
health_url=${HEALTH_URL:-http://127.0.0.1:5001/api/app/version}
health_tries=${HEALTH_TRIES:-30}
service=trackmate-api.service

say() { echo "==> $*"; }
fail() { echo "ERROR: $*" >&2; exit 1; }

say "Checking the server (nothing is changed yet)"
sudo -n true || fail "sudo needs a password for this user"
[ -f "$api_dir/TrackMate.Api.dll" ] || fail "no API installed at $api_dir"
[ -f "$site" ] || fail "nginx site $site not found"
[ -w "$downloads" ] || fail "can't write to $downloads"
sudo grep -q '^LocationEncryption__Key=.' "$env_file" || fail "LocationEncryption__Key is missing from $env_file; the API would refuse to start"
[[ $'\n'$(dotnet --list-runtimes) == *$'\n'"Microsoft.AspNetCore.App 10."* ]] || fail "the ASP.NET Core 10 runtime isn't installed"
sudo nginx -t 2>/dev/null || fail "the current nginx configuration is already broken"

staging=$(mktemp -d)
trap 'rm -rf "$staging"' EXIT
python3 -m zipfile -e "$incoming/api.zip" "$staging"
[ -f "$staging/TrackMate.Api.dll" ] || fail "api.zip doesn't contain the API"

if sudo grep -qE '^[[:space:]]*client_max_body_size' "$site"; then
    say "nginx upload limit already set: $(sudo grep -hE '^[[:space:]]*client_max_body_size' "$site" | sort -u | xargs)"
else
    say "Setting the nginx upload limit to 2 MB (voice messages)"
    sudo cp "$site" "$staging/nginx-site"
    sudo sed -i -E 's/^([[:space:]]*)server_name[[:space:]].*;.*$/&\n\1client_max_body_size 2m;/' "$site"
    if ! sudo grep -q 'client_max_body_size 2m;' "$site" || ! sudo nginx -t 2>/dev/null; then
        sudo cp "$staging/nginx-site" "$site"
        fail "couldn't update the nginx site; it has been restored"
    fi
    sudo systemctl reload nginx
fi

# Before the API: once it reports the new version, older apps are told to download this file.
say "Publishing the app as trackmate-$version.apk"
cp "$incoming/app.apk" "$downloads/.trackmate-$version.apk.part"
chmod 644 "$downloads/.trackmate-$version.apk.part"
mv -f "$downloads/.trackmate-$version.apk.part" "$downloads/trackmate-$version.apk"

backup="$api_dir-backup-$(date -u +%Y%m%d-%H%M%S)"
say "Backing up the current API to $backup"
cp -a "$api_dir" "$backup"

is_healthy() {
    local expected=$1 i
    for ((i = 0; i < health_tries; i++)); do
        if curl -fsS -m 5 "$health_url" 2>/dev/null | grep -qF "$expected"; then return 0; fi
        sleep 1
    done
    return 1
}

say "Installing API $version"
# Copied over the old files, not instead of them: firebase-service-account.json only exists here.
sudo systemctl stop "$service"
if cp -r "$staging/." "$api_dir/" && sudo systemctl start "$service" && is_healthy "\"$version\""; then
    say "API $version is running"
    exit 0
fi

# Safe only because the new API never answered: once it has saved messages, the old one can't
# read them (it doesn't know the new fields).
echo "ERROR: API $version didn't start. Putting the previous one back." >&2
sudo systemctl stop "$service" || true
mv "$api_dir" "$api_dir-failed-$(date -u +%Y%m%d-%H%M%S)"
cp -a "$backup" "$api_dir"
sudo systemctl start "$service"
if is_healthy '"version"'; then
    fail "the previous API is running again. See the cause on the VM: sudo journalctl -u $service -n 50"
fi
fail "THE API IS DOWN: the previous version didn't start either. Check the VM now: sudo journalctl -u $service -n 50"
