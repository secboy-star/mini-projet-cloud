"""Extract face embeddings in memory with YuNet and SFace.

Use OpenCV's face_recognition_sface_2021dec.onnx from Hugging Face
(opencv/face_recognition_sface, revision 3d7082438a6e4551e840c9b2bb60b71e8da4b524).
"""

import cv2
import numpy as np

from .detect_faces import detect_faces


class FaceEmbeddings:
    def __init__(self, detector_model, recognizer_model):
        self.detector = cv2.FaceDetectorYN.create(str(detector_model), "", (320, 320))
        self.recognizer = cv2.FaceRecognizerSF.create(str(recognizer_model), "")

    def extract(self, image):
        embeddings = []
        for face in detect_faces(self.detector, image):
            landmarks = np.asarray(face, dtype=np.float32)
            crop = self.recognizer.alignCrop(image, landmarks)
            embeddings.append(self.recognizer.feature(crop).copy())
        return embeddings
