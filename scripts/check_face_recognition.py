"""Check the local model endpoint with two distinct, synthetic face portraits."""

import argparse
import json
from base64 import b64encode
from urllib.request import Request, urlopen

import cv2
import numpy as np


def png(image):
    return b64encode(cv2.imencode(".png", image)[1]).decode("ascii")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("portraits", nargs=2)
    args = parser.parse_args()
    images = [cv2.imread(path) for path in args.portraits]
    if any(image is None for image in images):
        parser.error("Both synthetic portraits must be readable")
    images = [cv2.resize(image, (320, 320)) for image in images]
    references = [{"studentId": key, "bytes": png(image)} for key, image in zip(("E01", "E02"), images)]
    for photo, expected in ((cv2.flip(images[1], 1), ["E02"]), (np.hstack(images), ["E01", "E02"])):
        request = Request("http://127.0.0.1:8091/recognize", headers={"Content-Type": "application/json"},
                          data=json.dumps({"photo": png(photo), "references": references}).encode())
        with urlopen(request, timeout=15) as reply:
            if sorted(row["studentId"] for row in json.load(reply)) != expected:
                raise SystemExit(f"Unexpected candidates for {expected}")
    print("Synthetic portraits matched individually and in the group image.")
