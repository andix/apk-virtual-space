#!/usr/bin/env bash
# Menjalankan halaman privacy policy di 127.0.0.1:8120 lalu mengeceknya.
# Hostname publik virtualspace.aisumaserver.web.id didaftarkan terpisah di tunnel Cloudflare.
set -euo pipefail
cd "$(dirname "$0")"
docker compose up -d
sleep 1
code=$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:8120/ || true)
echo "Lokal: http://127.0.0.1:8120/ -> HTTP $code"
[ "$code" = 200 ]
