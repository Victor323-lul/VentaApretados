#!/usr/bin/env bash
set -euo pipefail

DIR="$(cd "$(dirname "$0")/pwa" && pwd)"
PORT="${1:-8080}"
IP=$(hostname -I 2>/dev/null | awk '{print $1}')

echo "=========================================================="
echo "  Heladería Lorena — Instalador Web App para iPhone / iPad"
echo "=========================================================="
echo "1. Conecta el iPhone a la misma red Wi-Fi que esta PC."
echo "2. Abre Safari en el iPhone y entra a:"
echo ""
echo "     http://${IP:-localhost}:${PORT}"
echo ""
echo "3. Toca el botón Compartir (cuadro con flecha arriba) y elige:"
echo "     'Agregar a pantalla de inicio'"
echo ""
echo "Quedará instalada en el iPhone con su ícono propio y funcionará"
echo "incluso sin conexión a internet."
echo "=========================================================="

cd "$DIR"
python3 -m http.server "$PORT"
