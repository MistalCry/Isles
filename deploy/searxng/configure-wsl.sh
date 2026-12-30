#!/usr/bin/env bash
# Run as root in the dedicated Isles-Search Ubuntu instance after installing requirements and Granian.
set -euo pipefail
cd /opt/searxng/src
test -x /opt/searxng/venv/bin/granian
install -d -o root -g searxng -m 750 /etc/searxng
if [ ! -e /etc/searxng/settings.yml ]; then
  umask 027
  cat >/etc/searxng/settings.yml <<EOF
use_default_settings:
  engines:
    keep_only: [360search, bing]
engines:
  - name: 360search
    disabled: false
    timeout: 6.0
  - name: bing
    disabled: false
    timeout: 6.0
server:
  secret_key: "$(openssl rand -hex 32)"
  limiter: false
  public_instance: false
  bind_address: "127.0.0.1"
  port: 8888
search:
  formats: [html, json]
outgoing:
  request_timeout: 5.0
  max_request_timeout: 9.0
EOF
  chown root:searxng /etc/searxng/settings.yml
fi
umask 022
cat >/etc/systemd/system/isles-search.service <<'UNIT'
[Unit]
Description=Isles local SearXNG
After=network.target

[Service]
Type=simple
User=searxng
Group=searxng
WorkingDirectory=/opt/searxng/src
Environment=SEARXNG_SETTINGS_PATH=/etc/searxng/settings.yml
Environment=PATH=/opt/searxng/venv/bin:/usr/bin:/bin
Environment=PYTHONDONTWRITEBYTECODE=1
CacheDirectory=searxng
ExecStart=/opt/searxng/venv/bin/granian --interface wsgi --host 127.0.0.1 --port 8888 --workers 1 searx.webapp:app
Restart=on-failure
RestartSec=5s
NoNewPrivileges=yes
ProtectSystem=strict
ProtectHome=true
PrivateTmp=true

[Install]
WantedBy=multi-user.target
UNIT
systemctl daemon-reload
systemctl enable isles-search
systemctl restart isles-search
for i in {1..25}; do
  if curl -fs http://127.0.0.1:8888/ >/dev/null; then echo "SearXNG ready"; exit 0; fi
  sleep 1
done
journalctl -u isles-search -n 24 --no-pager
exit 1
