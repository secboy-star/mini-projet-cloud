"""In-memory Swift PUT/GET fixture for synthetic images on localhost:8092."""

from http.server import BaseHTTPRequestHandler, HTTPServer


class SyntheticSwift(BaseHTTPRequestHandler):
    objects = {}
    def handle_object(self):
        if self.headers.get("X-Auth-Token") != "synthetic-token":
            return self.send_error(401)
        body = b""
        if self.command == "PUT":
            if self.path in self.objects and self.headers.get("If-None-Match") == "*":
                return self.send_error(412)
            length = self.headers.get("Content-Length", "")
            if not length.isascii() or not length.isdecimal() or len(length) > 7 or not 0 < int(length) <= 4 * 1024 * 1024:
                return self.send_error(400)
            self.objects[self.path] = self.rfile.read(int(length))
            status = 201
        else:
            body = self.objects.get(self.path, b"")
            status = 200 if body else 404
        self.send_response(status)
        self.end_headers()
        self.wfile.write(body)

    do_PUT = do_GET = handle_object

if __name__ == "__main__":
    HTTPServer(("127.0.0.1", 8092), SyntheticSwift).serve_forever()
