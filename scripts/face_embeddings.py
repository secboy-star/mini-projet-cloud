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

    def candidates(self, photo, references, minimum_score):
        """Return the best reference per face and the highest score per student."""
        if not references or not 0 <= minimum_score <= 1:
            raise ValueError("Reference images and a score threshold between zero and one are required")

        reference_vectors = {}
        for student_id, image in references.items():
            vectors = self.extract(image)
            if len(vectors) != 1:
                raise ValueError("Each reference image must contain exactly one face")
            reference_vectors[student_id] = vectors[0]

        best = {}
        for vector in self.extract(photo):
            scores = sorted(
                ((self.recognizer.match(vector, reference), student_id)
                 for student_id, reference in reference_vectors.items()),
                reverse=True,
            )
            score, student_id = scores[0]
            if score >= minimum_score and (len(scores) == 1 or score > scores[1][0]):
                best[student_id] = max(best.get(student_id, 0.0), min(score, 1.0))
        return [{"studentId": student_id, "score": score} for student_id, score in sorted(best.items())]
