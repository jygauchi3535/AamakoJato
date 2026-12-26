"""Local one-frame webcam diagnostic. Optional OpenCV; no output files."""
import base64
import sys
try:
    import cv2
except ImportError:
    print("NO_OPENCV", flush=True)
    raise SystemExit(2)
index = int(sys.argv[1])
if not 0 <= index <= 9:
    raise SystemExit(2)
cap = cv2.VideoCapture(index)
try:
    if cap.isOpened():
        for _ in range(12):
            ok, frame = cap.read()
            if ok:
                frame = cv2.resize(frame, (400, 225))
                ok, encoded = cv2.imencode(".jpg", frame)
                if ok:
                    print("FRAME " + base64.b64encode(encoded).decode("ascii"), flush=True)
                    break
        else:
            print("NO_FRAME", flush=True)
    else:
        print("NO_CAMERA", flush=True)
finally:
    cap.release()
