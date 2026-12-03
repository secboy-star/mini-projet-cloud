"""Local recognition service with optional YuNet and SFace models (port 8091)."""

import json
import sys
from base64 import b64decode
from http.server import BaseHTTPRequestHandler, HTTPServer


class SyntheticRecognition(BaseHTTPRequestHandler):
    encoder = None
    minimum_score = 0.0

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
            candidates = self.recognize(photo, body["references"])
        except (ValueError, TypeError, KeyError):
            return self.send_error(400)
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        self.wfile.write(json.dumps(candidates).encode())

    def recognize(self, photo, references):
        images = {ref["studentId"]: b64decode(ref["bytes"], validate=True) for ref in references}
        if len(images) != len(references) or any(not isinstance(key, str) or not key.strip() for key in images):
            raise ValueError("Reference identifiers must be unique non-empty strings")
        if self.encoder is None:
            return [{"studentId": key, "score": 1.0} for key, image in images.items() if image == photo]
        import cv2
        import numpy as np

        def decode(data):
            image = cv2.imdecode(np.frombuffer(data, dtype=np.uint8), cv2.IMREAD_COLOR) if data else None
            if image is None:
                raise ValueError("Invalid image")
            return image

        return self.encoder.candidates(decode(photo), {key: decode(image) for key, image in images.items()},
                                       self.minimum_score)

if __name__ == "__main__":
    if len(sys.argv) not in (1, 4):
        sys.exit("Usage: python3 -m scripts.synthetic_recognition [YUNET.onnx SFACE.onnx MINIMUM_SCORE]")
    if len(sys.argv) == 4:
        from .face_embeddings import FaceEmbeddings

        SyntheticRecognition.minimum_score = float(sys.argv[3])
        if not 0 <= SyntheticRecognition.minimum_score <= 1:
            sys.exit("MINIMUM_SCORE must be between zero and one")
        SyntheticRecognition.encoder = FaceEmbeddings(sys.argv[1], sys.argv[2])
    HTTPServer(("127.0.0.1", 8091), SyntheticRecognition).serve_forever()
