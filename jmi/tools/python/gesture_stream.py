"""Continuous mirrored local preview + offline MediaPipe gesture inference.
stdout protocol: STATUS key or FRAME category score fps ai_ready JPEG-base64.
No video files, network calls or application commands.
"""
import base64
import os
from pathlib import Path
import sys
import threading
import time

def status(key):
    print("STATUS", key, flush=True)

def make_recognizer():
    import mediapipe as mp
    model = Path(os.environ.get("JMI_GESTURE_MODEL") or Path(__file__).resolve().parents[2] / "models/gesture_recognizer.task")
    if not model.is_file():
        status("gestureModelMissing")
        return None, None
    options = mp.tasks.vision.GestureRecognizerOptions(
        base_options=mp.tasks.BaseOptions(model_asset_path=str(model)),
        running_mode=mp.tasks.vision.RunningMode.VIDEO, num_hands=2,
        min_hand_detection_confidence=0.55, min_hand_presence_confidence=0.55,
        min_tracking_confidence=0.55)
    return mp, mp.tasks.vision.GestureRecognizer.create_from_options(options)

EDGES = [(0,1),(1,2),(2,3),(3,4),(0,5),(5,6),(6,7),(7,8),(5,9),(9,10),(10,11),(11,12),
         (9,13),(13,14),(14,15),(15,16),(13,17),(0,17),(17,18),(18,19),(19,20)]

def classify(result):
    # No actuation when more than one hand is present or when classification is absent.
    if not result.hand_landmarks:
        return "None", 0
    if len(result.hand_landmarks) != 1 or len(result.gestures) != 1 or not result.gestures[0]:
        return "Unknown", 0
    category = result.gestures[0][0]
    name = category.category_name
    # A detected hand with classifier category None is ambiguous, not a neutral release.
    if name == "None":
        return "Unknown", 0
    if name not in {"Closed_Fist","Open_Palm","Pointing_Up","Thumb_Down","Thumb_Up","Victory","ILoveYou"}:
        return "Unknown", 0
    return name, min(100,max(0,int(category.score*100)))

def run(index):
    try:
        import cv2
    except ImportError:
        status("cameraDependency")
        return 2
    stop=threading.Event()
    def parent_exit():
        try:
            while os.read(sys.stdin.fileno(),1): pass
        finally: stop.set()
    threading.Thread(target=parent_exit, daemon=True).start()
    mp=recognizer=None
    try:
        mp,recognizer=make_recognizer()
    except ImportError:
        status("gestureDependency")
    except Exception:
        status("gestureModelFailed")
    cap=None
    try:
        cap=cv2.VideoCapture(index)
        if not cap.isOpened():
            cap.release()
            if sys.platform=="win32":
                cap=cv2.VideoCapture(index,cv2.CAP_DSHOW)
        if not cap.isOpened():
            status("cameraFailed")
            return 3
        cap.set(cv2.CAP_PROP_FRAME_WIDTH,640)
        cap.set(cv2.CAP_PROP_FRAME_HEIGHT,480)
        cap.set(cv2.CAP_PROP_BUFFERSIZE,1)
        status("gestureAiReady" if recognizer else "gesturePreviewOnly")
        last_ms=-1
        start=time.monotonic()
        last_frame=start
        fps=0.0
        misses=0
        while not stop.is_set():
            tick=time.monotonic()
            ok,raw=cap.read()
            if not ok or raw is None:
                misses+=1
                if misses>=10:
                    status("cameraFailed")
                    return 4
                time.sleep(.05)
                continue
            misses=0
            mirrored=cv2.flip(raw,1)
            # Letterbox to preserve aspect ratio, both display and inference use same coordinates.
            import numpy as np
            h0,w0=mirrored.shape[:2]
            scale=min(320/w0,180/h0)
            w1,h1=max(1,round(w0*scale)),max(1,round(h0*scale))
            image=np.zeros((180,320,3),dtype=np.uint8)
            x0,y0=(320-w1)//2,(180-h1)//2
            image[y0:y0+h1,x0:x0+w1]=cv2.resize(mirrored,(w1,h1))
            name,score="None",0
            if recognizer:
                try:
                    rgb=cv2.cvtColor(image,cv2.COLOR_BGR2RGB)
                    timestamp=max(last_ms+1,int((tick-start)*1000))
                    last_ms=timestamp
                    result=recognizer.recognize_for_video(mp.Image(image_format=mp.ImageFormat.SRGB,data=rgb),timestamp)
                    name,score=classify(result)
                    h,w=image.shape[:2]
                    for hand in result.hand_landmarks:
                        pts=[(int(pt.x*w),int(pt.y*h)) for pt in hand]
                        for a,b in EDGES:
                            if a<len(pts) and b<len(pts):cv2.line(image,pts[a],pts[b],(0,220,100),2)
                        for pt in pts:cv2.circle(image,pt,3,(0,220,255),-1)
                except Exception:
                    recognizer.close()
                    recognizer=None
                    status("gestureModelFailed")
            dt=max(.001,tick-last_frame)
            fps=min(60,0.85*fps+0.15/dt)
            last_frame=tick
            ok,jpeg=cv2.imencode(".jpg",image,[cv2.IMWRITE_JPEG_QUALITY,80])
            if ok:
                print("FRAME",name,score,f"{fps:.1f}",int(recognizer is not None),base64.b64encode(jpeg).decode("ascii"),flush=True)
            stop.wait(max(0,.067-(time.monotonic()-tick)))
        return 0
    finally:
        if cap is not None:cap.release()
        if recognizer is not None:recognizer.close()

if __name__=="__main__":
    try:
        index=int(sys.argv[1])
        if not 0<=index<=9:raise ValueError("camera index")
        raise SystemExit(run(index))
    except BrokenPipeError:
        raise SystemExit(0)
    except Exception:
        status("cameraFailed")
        raise SystemExit(1)
