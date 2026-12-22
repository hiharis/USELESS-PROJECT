"""MoodTunes embedded Python mood engine.

Uses ONLY the Python standard library (no pip packages).
All mood thresholds, classification logic, and regional song catalogs live here.
"""

import json
import re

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
DEFAULT_REGION = "pakistani"

# ---------------------------------------------------------------------------
# Song catalog organized strictly by region -> mood (16 lists x 5 songs)
# Angry playlists intentionally feature calming songs.
# ---------------------------------------------------------------------------
SONGS_BY_REGION = {
    "pakistani": {
        "happy": [
            {"title": "Pasoori", "artist": "Ali Sethi & Shae Gill"},
            {"title": "Afreen Afreen", "artist": "Rahat Fateh Ali Khan & Momina Mustehsan"},
            {"title": "Billo De Ghar", "artist": "Abrar-ul-Haq"},
            {"title": "Kana Yaari", "artist": "Kaifi Khalil, Eva B & Abdul Wahab Bugti"},
            {"title": "Dil Dil Pakistan", "artist": "Vital Signs"},
        ],
        "sad": [
            {"title": "Kahani Suno 2.0", "artist": "Kaifi Khalil"},
            {"title": "Aadat", "artist": "Atif Aslam"},
            {"title": "Woh Humsafar Tha", "artist": "Qurat-ul-Ain Balouch"},
            {"title": "Tera Woh Pyar", "artist": "Momina Mustehsan & Asim Azhar"},
            {"title": "Mera Bichra Yaar", "artist": "Strings"},
        ],
        "angry": [
            {"title": "Tu Jhoom", "artist": "Naseebo Lal & Abida Parveen"},
            {"title": "Aaj Jaane Ki Zid Na Karo", "artist": "Farida Khanum"},
            {"title": "Aankhon Ke Sagar", "artist": "Fuzon"},
            {"title": "Chan Kithan", "artist": "Ali Sethi"},
            {"title": "Chaap Tilak", "artist": "Abida Parveen & Rahat Fateh Ali Khan"},
        ],
        "neutral": [
            {"title": "Iraaday", "artist": "Abdul Hannan & Rovalio"},
            {"title": "Bikhra", "artist": "Abdul Hannan & Rovalio"},
            {"title": "Sajni", "artist": "Jal"},
            {"title": "Duur", "artist": "Strings"},
            {"title": "Aitebar", "artist": "Vital Signs"},
        ],
    },
    "indian": {
        "happy": [
            {"title": "Badtameez Dil", "artist": "Benny Dayal & Shefali Alvares"},
            {"title": "Gallan Goodiyaan", "artist": "Yashita Sharma, Manish Kumar Tipu & Farhan Akhtar"},
            {"title": "Kala Chashma", "artist": "Amar Arshi, Badshah & Neha Kakkar"},
            {"title": "London Thumakda", "artist": "Labh Janjua, Sonu Kakkar & Neha Kakkar"},
            {"title": "Kar Gayi Chull", "artist": "Badshah, Fazilpuria & Neha Kakkar"},
        ],
        "sad": [
            {"title": "Tum Hi Ho", "artist": "Arijit Singh"},
            {"title": "Channa Mereya", "artist": "Arijit Singh"},
            {"title": "Agar Tum Saath Ho", "artist": "Alka Yagnik & Arijit Singh"},
            {"title": "Tujhe Kitna Chahne Lage", "artist": "Arijit Singh"},
            {"title": "Kal Ho Naa Ho", "artist": "Sonu Nigam"},
        ],
        "angry": [
            {"title": "Kun Faya Kun", "artist": "A.R. Rahman, Javed Ali & Mohit Chauhan"},
            {"title": "Ilahi", "artist": "Arijit Singh"},
            {"title": "Kabira", "artist": "Tochi Raina & Rekha Bhardwaj"},
            {"title": "Iktara", "artist": "Kavita Seth & Amitabh Bhattacharya"},
            {"title": "Lag Ja Gale", "artist": "Lata Mangeshkar"},
        ],
        "neutral": [
            {"title": "Kesariya", "artist": "Arijit Singh"},
            {"title": "Raataan Lambiyan", "artist": "Jubin Nautiyal & Asees Kaur"},
            {"title": "Tera Ban Jaunga", "artist": "Akhil Sachdeva & Tulsi Kumar"},
            {"title": "Shayad", "artist": "Arijit Singh"},
            {"title": "Safarnama", "artist": "Lucky Ali"},
        ],
    },
    "american": {
        "happy": [
            {"title": "Happy", "artist": "Pharrell Williams"},
            {"title": "Can't Stop the Feeling!", "artist": "Justin Timberlake"},
            {"title": "Shake It Off", "artist": "Taylor Swift"},
            {"title": "24K Magic", "artist": "Bruno Mars"},
            {"title": "Good as Hell", "artist": "Lizzo"},
        ],
        "sad": [
            {"title": "All Too Well", "artist": "Taylor Swift"},
            {"title": "Drivers License", "artist": "Olivia Rodrigo"},
            {"title": "When the Party's Over", "artist": "Billie Eilish"},
            {"title": "Say Something", "artist": "A Great Big World"},
            {"title": "Lose You to Love Me", "artist": "Selena Gomez"},
        ],
        "angry": [
            {"title": "Banana Pancakes", "artist": "Jack Johnson"},
            {"title": "Better Together", "artist": "Jack Johnson"},
            {"title": "What a Wonderful World", "artist": "Louis Armstrong"},
            {"title": "Come Away with Me", "artist": "Norah Jones"},
            {"title": "Gravity", "artist": "John Mayer"},
        ],
        "neutral": [
            {"title": "Sunflower", "artist": "Post Malone & Swae Lee"},
            {"title": "Counting Stars", "artist": "OneRepublic"},
            {"title": "Flowers", "artist": "Miley Cyrus"},
            {"title": "Cruel Summer", "artist": "Taylor Swift"},
            {"title": "Just the Way You Are", "artist": "Bruno Mars"},
        ],
    },
    "european": {
        "happy": [
            {"title": "Levitating", "artist": "Dua Lipa"},
            {"title": "Wake Me Up", "artist": "Avicii"},
            {"title": "Dancing Queen", "artist": "ABBA"},
            {"title": "Don't Stop Me Now", "artist": "Queen"},
            {"title": "Take On Me", "artist": "a-ha"},
        ],
        "sad": [
            {"title": "Someone Like You", "artist": "Adele"},
            {"title": "Fix You", "artist": "Coldplay"},
            {"title": "Someone You Loved", "artist": "Lewis Capaldi"},
            {"title": "Another Love", "artist": "Tom Odell"},
            {"title": "Stay with Me", "artist": "Sam Smith"},
        ],
        "angry": [
            {"title": "Weightless", "artist": "Marconi Union"},
            {"title": "Here Comes the Sun", "artist": "The Beatles"},
            {"title": "Let It Be", "artist": "The Beatles"},
            {"title": "Clair de Lune", "artist": "Claude Debussy"},
            {"title": "Orinoco Flow", "artist": "Enya"},
        ],
        "neutral": [
            {"title": "Perfect", "artist": "Ed Sheeran"},
            {"title": "Viva la Vida", "artist": "Coldplay"},
            {"title": "Bitter Sweet Symphony", "artist": "The Verve"},
            {"title": "Alors on danse", "artist": "Stromae"},
            {"title": "Photograph", "artist": "Ed Sheeran"},
        ],
    },
}

VALID_MOODS = ("happy", "sad", "angry", "neutral")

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


def _normalize_region(region: str) -> str:
    key = (region or DEFAULT_REGION).strip().lower()
    return key if key in SONGS_BY_REGION else DEFAULT_REGION


def _normalize_mood(mood: str) -> str:
    key = (mood or "neutral").strip().lower()
    return key if key in VALID_MOODS else "neutral"


def calibrate(measurements_json: str) -> str:
    """Save the user's averaged neutral face measurements as the baseline."""
    global _neutral_baseline
    baseline = _parse_measurements(measurements_json)
    _neutral_baseline = baseline
    return json.dumps({
        "ok": True,
        "baseline": _round_dict(baseline),
    })


def get_songs(mood: str, region: str = DEFAULT_REGION) -> str:
    """Return 5 region-specific well-known songs for the requested mood as JSON."""
    mood_key = _normalize_mood(mood)
    region_key = _normalize_region(region)
    return json.dumps({
        "mood": mood_key,
        "region": region_key,
        "songs": SONGS_BY_REGION[region_key][mood_key],
    })


def detect(measurements_json: str, region: str = DEFAULT_REGION) -> str:
    """Compare averaged measurements against neutral baseline and pick a mood.

    Returns JSON containing:
      mood, region, calibrated, measurements, baseline, deltas, scores, songs
    """
    measurements = _parse_measurements(measurements_json)
    region_key = _normalize_region(region)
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

    songs_payload = json.loads(get_songs(chosen_mood, region_key))
    return json.dumps({
        "mood": songs_payload["mood"],
        "region": songs_payload["region"],
        "calibrated": calibrated,
        "measurements": _round_dict(measurements),
        "baseline": _round_dict(baseline),
        "deltas": _round_dict(deltas),
        "scores": _round_dict(scores, 2),
        "songs": songs_payload["songs"],
    })


# ---------------------------------------------------------------------------
# Text & Voice mood detection (pure standard library, whole-word + negation)
# ---------------------------------------------------------------------------

NO_MATCH_MESSAGE = (
    "I couldn't recognize a mood. Try words like happy, sad, angry, or calm."
)

NEGATION_WINDOW = 3

NEGATION_WORDS = {
    "not", "no", "never", "hardly", "barely", "neither", "nor", "nothing",
    "without", "don't", "dont", "doesn't", "doesnt", "didn't", "didnt",
    "isn't", "isnt", "aren't", "arent", "wasn't", "wasnt", "weren't", "werent",
    "can't", "cant", "couldn't", "couldnt", "won't", "wont", "wouldn't", "wouldnt",
    "haven't", "havent", "hasn't", "hasnt", "hadn't", "hadnt", "ain't", "aint",
    "shouldn't", "shouldnt",
}

CLAUSE_BREAK_WORDS = {"but", "however", "though", "although", "yet"}

MOOD_KEYWORDS = {
    "happy": {
        "happy", "joy", "joyful", "excited", "cheerful", "glad", "delighted",
        "great", "awesome", "amazing", "wonderful", "thrilled", "elated",
        "ecstatic", "smiling", "smile", "fantastic", "good", "blessed",
        "celebrating", "celebrate", "pumped", "upbeat", "grateful", "positive",
        "bright", "lovely", "stoked", "jolly", "merry", "euphoric", "overjoyed",
        "proud", "hopeful", "hyped", "energetic", "fun",
    },
    "sad": {
        "sad", "upset", "lonely", "alone", "depressed", "down", "unhappy",
        "heartbroken", "cry", "crying", "cried", "gloomy", "miserable", "blue",
        "hurt", "hurting", "grief", "hopeless", "melancholy", "bummed",
        "tearful", "tears", "sorrow", "broken", "empty", "lost", "homesick",
        "disappointed", "devastated", "awful", "terrible", "bad", "low", "sigh",
        "regret", "miss", "missing",
    },
    "angry": {
        "angry", "mad", "annoyed", "annoying", "furious", "frustrated",
        "frustrating", "irritated", "irritating", "rage", "raging", "pissed",
        "livid", "hate", "hating", "bitter", "outraged", "enraged",
        "aggravated", "grumpy", "fuming", "infuriated", "hostile", "resentful",
        "stressed", "stress", "ticked", "fedup", "snappy", "angryish", "boiled",
    },
    "neutral": {
        "neutral", "calm", "okay", "ok", "fine", "alright", "normal", "chill",
        "relaxed", "relaxing", "peaceful", "steady", "meh", "average", "quiet",
        "serene", "composed", "balanced", "content", "tired", "sleepy", "bored",
        "ordinary", "mellow", "mild", "whatever", "easy",
    },
}

NEGATED_FALLBACK_MOOD = {
    "happy": "sad",
    "sad": "neutral",
    "angry": "neutral",
    "neutral": None,
}

_CLAUSE_SPLIT_RE = re.compile(r"[,.!?;:\n\r()\[\]{}\"]+")
_WORD_RE = re.compile(r"[a-z]+(?:'[a-z]+)?")


def detect_text(text: str, region: str = DEFAULT_REGION) -> str:
    """Detect mood from free-form English text (typed or spoken).

    Ignores case and punctuation, matches whole words, and respects negation
    within a short window inside each clause (e.g. "I am not happy" never
    returns happy). Reuses get_songs(mood, region) for the returned playlist.
    """
    raw_text = (text or "").strip()
    region_key = _normalize_region(region)
    if not raw_text:
        return json.dumps({
            "matched": False,
            "message": NO_MATCH_MESSAGE,
            "text": raw_text,
            "region": region_key,
            "matched_words": [],
            "scores": {m: 0.0 for m in VALID_MOODS},
        })

    scores = {"happy": 0.0, "sad": 0.0, "angry": 0.0, "neutral": 0.0}
    matched_words = []

    clauses = _CLAUSE_SPLIT_RE.split(raw_text.lower())
    for clause in clauses:
        tokens = _WORD_RE.findall(clause)
        negate_remaining = 0

        for word in tokens:
            if word in CLAUSE_BREAK_WORDS:
                negate_remaining = 0
                continue

            if word in NEGATION_WORDS:
                negate_remaining = NEGATION_WINDOW
                continue

            matched_mood = None
            for mood_key, keywords in MOOD_KEYWORDS.items():
                if word in keywords:
                    matched_mood = mood_key
                    break

            if matched_mood is not None:
                if negate_remaining > 0:
                    fallback = NEGATED_FALLBACK_MOOD[matched_mood]
                    if fallback is not None:
                        scores[fallback] += 0.8
                    matched_words.append(f"not {word}->{fallback or 'skip'}")
                    negate_remaining = 0
                else:
                    scores[matched_mood] += 1.0
                    matched_words.append(f"{word}->{matched_mood}")
            elif negate_remaining > 0:
                negate_remaining -= 1

    if "so-so" in raw_text.lower():
        scores["neutral"] += 1.0
        matched_words.append("so-so->neutral")

    best_mood = max(scores.keys(), key=lambda m: scores[m])
    best_score = scores[best_mood]

    if best_score <= 0.0:
        return json.dumps({
            "matched": False,
            "message": NO_MATCH_MESSAGE,
            "text": raw_text,
            "region": region_key,
            "matched_words": matched_words,
            "scores": _round_dict(scores, 2),
        })

    songs_payload = json.loads(get_songs(best_mood, region_key))
    return json.dumps({
        "matched": True,
        "mood": songs_payload["mood"],
        "region": songs_payload["region"],
        "text": raw_text,
        "matched_words": matched_words,
        "scores": _round_dict(scores, 2),
        "songs": songs_payload["songs"],
    })
