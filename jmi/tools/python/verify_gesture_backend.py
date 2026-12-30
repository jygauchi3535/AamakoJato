"""Verify installed MediaPipe/model inference separately from a camera."""
import sys
import numpy as np
import cv2
import mediapipe as mp
options=mp.tasks.vision.GestureRecognizerOptions(base_options=mp.tasks.BaseOptions(model_asset_path=sys.argv[1]),running_mode=mp.tasks.vision.RunningMode.VIDEO,num_hands=2)
with mp.tasks.vision.GestureRecognizer.create_from_options(options) as r:
    image=mp.Image(image_format=mp.ImageFormat.SRGB,data=np.zeros((180,320,3),dtype=np.uint8))
    for t in (1,100,200): result=r.recognize_for_video(image,t)
    assert not result.hand_landmarks, "Unexpected hand on blank frame"
print("PASS: actual local model initialization and three inference calls; no camera tested.")
