"""MoodTunes embedded Python mood engine.

Uses ONLY the Python standard library (no pip packages).
All mood thresholds, classification logic, and song catalogs live here.
"""

import json

# ---------------------------------------------------------------------------
# Named threshold constants (tune these during testing or college demo)
# ---------------------------------------------------------------------------

# Smile probability delta (0.0 to 1.0) vs neutral baseline
HAPPY_SMILE_DELTA_STRONG = 0.25
HAPPY_SMILE_DELTA_MILD = 0.12
HAPPY_SMILE_ABSOLUTE = 0.55

# Normalized mouth corner height delta: positive = corners lifted (smile),
# negative = corners drooping down (frown/sad). All divided by face width.
HAPPY_MOUTH_CORNER_DELTA = 0.010
SAD_MOUTH_CORNER_DELTA = -0.008

# Smile drop from baseline that hints at sadness
SAD_SMILE_DELTA = -0.05

# Normalized eyebrow height delta: negative = eyebrows pulled down (angry/sad)
SAD_EYEBROW_HEIGHT_DELTA = -0.006
ANGRY_EYEBROW_HEIGHT_DELTA = -0.010

# Normalized eyebrow gap delta: negative = eyebrows drawn closer (furrowed brow)
ANGRY_EYEBROW_GAP_DELTA = -0.012

# Minimum winning score required to override "neutral"
MIN_MOOD_SCORE = 1.0

# Margin a non-neutral mood needs above the runner-up (prevents flicker)
TIE_MARGIN = 0.15

# Default neutral baseline used only if detect() is called before calibrate()
DEFAULT_BASELINE = {
    "smile": 0.10,
    "mouth_corner_height": 0.005,
    "eyebrow_height": 0.110,
    "eyebrow_gap": 0.220,
}

REQUIRED_KEYS = ("smile", "mouth_corner_height", "eyebrow_height", "eyebrow_gap")

# Song catalog stored solely in Python (5 well-known songs per mood)
SONGS = {
    "happy": [
        {"title": "Happy", "artist": "Pharrell Williams"},
        {"title": "Uptown Funk", "artist": "Mark Ronson ft. Bruno Mars"},
        {"title": "Can't Stop the Feeling!", "artist": "Justin Timberlake"},
        {"title": "Walking on Sunshine", "artist": "Katrina and the Waves"},
        {"title": "Good as Hell", "artist": "Lizzo"},
    ],
    "sad": [
        {"title": "Someone Like You", "artist": "Adele"},
        {"title": "Fix You", "artist": "Coldplay"},
        {"title": "Let Her Go", "artist": "Passenger"},
        {"title": "Say Something", "artist": "A Great Big World"},
        {"title": "Someone You Loved", "artist": "Lewis Capaldi"},
    ],
    "angry": [
        {"title": "Weightless", "artist": "Marconi Union"},
        {"title": "Here Comes the Sun", "artist": "The Beatles"},
        {"title": "Let It Be", "artist": "The Beatles"},
        {"title": "Banana Pancakes", "artist": "Jack Johnson"},
        {"title": "Three Little Birds", "artist": "Bob Marley"},
    ],
    "neutral": [
        {"title": "Sunflower", "artist": "Post Malone and Swae Lee"},
        {"title": "Perfect", "artist": "Ed Sheeran"},
        {"title": "Riptide", "artist": "Vance Joy"},
        {"title": "Counting Stars", "artist": "OneRepublic"},
        {"title": "Viva la Vida", "artist": "Coldplay"},
    ],
}

# Saved neutral baseline for the current user
_neutral_baseline = None


def _parse_measurements(measurements_json: str) -> dict:
    """Parse and validate incoming face measurements JSON."""
    data = json.loads(measurements_json)
    if not isinstance(data, dict):
        raise ValueError("Measurements JSON must be an object.")
    parsed = {}
    for key in REQUIRED_KEYS:
        if key not in data or data[key] is None:
            raise ValueError(f"Missing measurement field: {key}")
        parsed[key] = float(data[key])
    return parsed


def _round_dict(values: dict, digits: int = 4) -> dict:
    return {k: round(float(v), digits) for k, v in values.items()}


def calibrate(measurements_json: str) -> str:
    """Save the user's averaged neutral face measurements as the baseline."""
    global _neutral_baseline
    baseline = _parse_measurements(measurements_json)
    _neutral_baseline = baseline
    return json.dumps({
        "ok": True,
        "baseline": _round_dict(baseline),
    })


def get_songs(mood: str) -> str:
    """Return 5 well-known songs for the requested mood as JSON."""
    key = (mood or "neutral").strip().lower()
    if key not in SONGS:
        key = "neutral"
    return json.dumps({
        "mood": key,
        "songs": SONGS[key],
    })


def detect(measurements_json: str) -> str:
    """Compare averaged measurements against neutral baseline and pick a mood.

    Returns JSON containing:
      mood, calibrated, measurements, baseline, deltas, scores, songs
    """
    measurements = _parse_measurements(measurements_json)
    calibrated = _neutral_baseline is not None
    baseline = _neutral_baseline if calibrated else DEFAULT_BASELINE

    # Differences relative to the user's relaxed neutral face
    deltas = {
        key: measurements[key] - baseline[key]
        for key in REQUIRED_KEYS
    }

    d_smile = deltas["smile"]
    d_mouth = deltas["mouth_corner_height"]
    d_brow_h = deltas["eyebrow_height"]
    d_brow_gap = deltas["eyebrow_gap"]

    # Score each mood transparently so the debug switch can inspect every factor
    happy_score = 0.0
    if d_smile >= HAPPY_SMILE_DELTA_STRONG:
        happy_score += 2.0 + (d_smile - HAPPY_SMILE_DELTA_STRONG) * 2.0
    elif d_smile >= HAPPY_SMILE_DELTA_MILD:
        happy_score += 1.0 + (d_smile - HAPPY_SMILE_DELTA_MILD) * 2.0
    if measurements["smile"] >= HAPPY_SMILE_ABSOLUTE:
        happy_score += 1.2
    if d_mouth >= HAPPY_MOUTH_CORNER_DELTA:
        happy_score += 1.0 + min(1.5, (d_mouth - HAPPY_MOUTH_CORNER_DELTA) * 40.0)

    sad_score = 0.0
    if d_mouth <= SAD_MOUTH_CORNER_DELTA:
        sad_score += 1.3 + min(1.5, (SAD_MOUTH_CORNER_DELTA - d_mouth) * 45.0)
    if d_smile <= SAD_SMILE_DELTA:
        sad_score += 0.6 + min(1.0, (SAD_SMILE_DELTA - d_smile) * 2.5)
    if d_brow_h <= SAD_EYEBROW_HEIGHT_DELTA and d_brow_gap > ANGRY_EYEBROW_GAP_DELTA:
        sad_score += 0.6 + min(0.8, (SAD_EYEBROW_HEIGHT_DELTA - d_brow_h) * 25.0)

    angry_score = 0.0
    if d_brow_h <= ANGRY_EYEBROW_HEIGHT_DELTA:
        angry_score += 1.2 + min(1.5, (ANGRY_EYEBROW_HEIGHT_DELTA - d_brow_h) * 40.0)
    if d_brow_gap <= ANGRY_EYEBROW_GAP_DELTA:
        angry_score += 1.3 + min(1.5, (ANGRY_EYEBROW_GAP_DELTA - d_brow_gap) * 40.0)
    if d_smile <= SAD_SMILE_DELTA and d_brow_h <= SAD_EYEBROW_HEIGHT_DELTA:
        angry_score += 0.5

    # Neutral holds a steady baseline score so small noise stays neutral
    neutral_score = 0.9

    scores = {
        "happy": happy_score,
        "sad": sad_score,
        "angry": angry_score,
        "neutral": neutral_score,
    }

    # Pick highest non-neutral mood only if it clears MIN_MOOD_SCORE and beats runner-up
    non_neutral = sorted(
        [(m, scores[m]) for m in ("happy", "sad", "angry")],
        key=lambda item: item[1],
        reverse=True,
    )
    top_mood, top_score = non_neutral[0]
    runner_up_score = non_neutral[1][1]

    if top_score >= MIN_MOOD_SCORE and (top_score - runner_up_score) >= TIE_MARGIN:
        chosen_mood = top_mood
    else:
        chosen_mood = "neutral"

    return json.dumps({
        "mood": chosen_mood,
        "calibrated": calibrated,
        "measurements": _round_dict(measurements),
        "baseline": _round_dict(baseline),
        "deltas": _round_dict(deltas),
        "scores": _round_dict(scores, 2),
        "songs": SONGS[chosen_mood],
    })
