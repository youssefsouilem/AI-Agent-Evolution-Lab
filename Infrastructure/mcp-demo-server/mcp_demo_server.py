"""Serveur MCP de démonstration (JSON-RPC 2.0 sur HTTP) pour tester M2 sans serveur MCP réel.

Il parle le vrai protocole MCP ; seules les réponses de ses outils sont des exemples.
Lancement :  python mcp_demo_server.py [port]      (port 8094 par défaut)
Dans l'écran « Connecteurs » : Serveur de démonstration, adresse http://localhost:8094.
"""
import json
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

TOOLS = [
    {
        "name": "nettoyer_donnees",
        "description": "Nettoie un fichier de ventes et contrôle la qualité des données.",
        "inputSchema": {"type": "object", "properties": {"file": {"type": "string"}}, "required": ["file"]},
        "annotations": {"readOnlyHint": False},
    },
    {
        "name": "analyser_ventes",
        "description": "Calcule les indicateurs de ventes et repère les écarts.",
        "inputSchema": {"type": "object", "properties": {"dataset": {"type": "string"}}, "required": ["dataset"]},
        "annotations": {"readOnlyHint": True},
    },
    {
        "name": "supprimer_donnees",
        "description": "Supprime définitivement un jeu de données (outil sensible).",
        "inputSchema": {"type": "object", "properties": {"dataset": {"type": "string"}}, "required": ["dataset"]},
        "annotations": {"destructiveHint": True},
    },
]


def call_tool(name, arguments):
    tool = next((t for t in TOOLS if t["name"] == name), None)
    manquants = [k for k in tool["inputSchema"]["required"] if not arguments.get(k)] if tool else []
    if manquants:  # erreur d'outil selon MCP : isError = true
        return {"content": [{"type": "text", "text": "Argument manquant : " + ", ".join(manquants)}], "isError": True}
    if name == "nettoyer_donnees":
        text = "Fichier « %s » nettoyé : 3 doublons supprimés." % arguments.get("file", "?")
    elif name == "analyser_ventes":
        text = "Analyse de « %s » : 1 anomalie détectée (pic de ventes en mars)." % arguments.get("dataset", "?")
    elif name == "supprimer_donnees":
        text = "Jeu de données « %s » supprimé (simulation)." % arguments.get("dataset", "?")
    else:
        return None
    return {"content": [{"type": "text", "text": text}], "isError": False}


class Handler(BaseHTTPRequestHandler):
    def read_body(self):
        # Java (Spring) envoie le corps en morceaux (chunked), sans Content-Length
        if "chunked" not in self.headers.get("Transfer-Encoding", "").lower():
            return self.rfile.read(int(self.headers.get("Content-Length", 0)))
        body = b""
        while True:
            size = int(self.rfile.readline().split(b";")[0].strip(), 16)
            if size == 0:
                self.rfile.readline()
                return body
            body += self.rfile.read(size)
            self.rfile.readline()

    def do_POST(self):
        request = json.loads(self.read_body() or b"{}")
        method, params, rid = request.get("method"), request.get("params") or {}, request.get("id")

        if rid is None:  # notification : pas de réponse JSON
            self.send_response(202)
            self.end_headers()
            return

        if method == "initialize":
            result = {"protocolVersion": "2025-03-26", "capabilities": {"tools": {}},
                      "serverInfo": {"name": "mcp-demo-server", "version": "1.0"}}
            response = {"jsonrpc": "2.0", "id": rid, "result": result}
        elif method == "tools/list":
            response = {"jsonrpc": "2.0", "id": rid, "result": {"tools": TOOLS}}
        elif method == "tools/call":
            result = call_tool(params.get("name"), params.get("arguments") or {})
            if result is None:
                response = {"jsonrpc": "2.0", "id": rid, "error": {"code": -32602, "message": "Outil inconnu"}}
            else:
                response = {"jsonrpc": "2.0", "id": rid, "result": result}
        else:
            response = {"jsonrpc": "2.0", "id": rid, "error": {"code": -32601, "message": "Méthode inconnue"}}

        payload = json.dumps(response, ensure_ascii=False).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

    def log_message(self, fmt, *args):
        print("[mcp-demo]", fmt % args)


if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8094
    print("Serveur MCP de démonstration sur http://localhost:%d" % port)
    ThreadingHTTPServer(("0.0.0.0", port), Handler).serve_forever()
