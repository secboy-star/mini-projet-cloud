"""Detect face boxes using a local YuNet ONNX file from Hugging Face.

Model: opencv/face_detection_yunet at revision 3cc26e7f1014a5ee5d74a42acee58bafc9d0a310.
Install opencv-python-headless and pass the face_detection_yunet_2023mar.onnx file.
"""

import argparse
import json

import cv2


def detect_faces(detector, image):
    height, width = image.shape[:2]
    detector.setInputSize((width, height))
    _, faces = detector.detect(image)
    return [] if faces is None else faces.tolist()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("model")
    parser.add_argument("image")
    args = parser.parse_args()

    image = cv2.imread(args.image)
    if image is None:
        parser.error("Could not decode the image")
    detector = cv2.FaceDetectorYN.create(args.model, "", (320, 320))
    print(json.dumps([face[:4] for face in detect_faces(detector, image)]))
