"""Unit checks for the Python recognition-result contract, no AI model or camera."""
from types import SimpleNamespace as NS
from gesture_stream import classify
def pose(name,score,hand_count=1):
    return NS(hand_landmarks=[[]]*hand_count,gestures=[[NS(category_name=name,score=score)]])
cases=[
    (pose("Open_Palm",.93),("Open_Palm",93)),
    (pose("Thumb_Up",.88),("Thumb_Up",88)),
    (pose("Closed_Fist",.99),("Closed_Fist",99)),
    (pose("Victory",.91),("Victory",91)),
    (pose("Thumb_Up",.99,0),("None",0)),
    (pose("Thumb_Up",.99,2),("Unknown",0)),
    (pose("unexpected",.99),("Unknown",0)),
    (pose("None",.99),("Unknown",0)),
    (NS(hand_landmarks=[[]],gestures=[]),("Unknown",0)),
]
for x,expected in cases:
    assert classify(x)==expected,(classify(x),expected)
print(f"Python gesture result contract: {len(cases)}/{len(cases)} passed (synthetic inference results)")
