"""Local test service: run python3 scripts/synthetic_recognition.py (port 8091)."""

import json
from base64 import b64decode
from http.server import BaseHTTPRequestHandler, HTTPServer


class SyntheticRecognition(BaseHTTPRequestHandler):
    def do_POST(self):
        if self.path != "/recognize":
            return self.send_error(404)
        try:
            size = int(self.headers.get("Content-Length", "0"))
            if not 0 < size <= 4 * 1024 * 1024:
                raise ValueError("Invalid request length")
            body = json.loads(self.rfile.read(size))
            photo = b64decode(body["photo"], validate=True)
            if not photo or not isinstance(body["references"], list):
                raise ValueError("Invalid synthetic images")
            candidates = [{"studentId": ref["studentId"], "score": 1.0}
                          for ref in body["references"] if b64decode(ref["bytes"], validate=True) == photo]
        except (ValueError, TypeError, KeyError):
            return self.send_error(400)
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        self.wfile.write(json.dumps(candidates).encode())

if __name__ == "__main__":
    HTTPServer(("127.0.0.1", 8091), SyntheticRecognition).serve_forever()
