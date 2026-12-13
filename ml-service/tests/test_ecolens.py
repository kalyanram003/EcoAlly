"""Unit and API tests for EcoLens. Run from ml-service/: python -m pytest -q"""
import os

os.environ["PLANTNET_API_KEY"] = ""  # never call PlantNet from tests

import numpy as np
import pytest
from fastapi.testclient import TestClient
from PIL import Image

from main import app, classifier
from utils.image_utils import detect_cheating

client = TestClient(app)


def noisy_image(w=640, h=480, seed=0):
    rng = np.random.default_rng(seed)
    return Image.fromarray(rng.integers(0, 255, (h, w, 3), dtype=np.uint8))


# ── Model loading ────────────────────────────────────────────────────────────

def test_finetuned_weights_load_with_matching_class_list():
    assert classifier.is_finetuned
    assert classifier.classes == ["irrelevant", "plant"]
    assert classifier.model.classifier[1].out_features == len(classifier.classes)


def test_health_reports_finetuned():
    body = client.get("/health").json()
    assert body["finetuned"] is True
    assert body["autoApproveThreshold"] >= 0.9


# ── Decision rules ───────────────────────────────────────────────────────────

@pytest.mark.parametrize("score,needs_review,category,conf,expected_cat,decision", [
    (95, False, "plant", 0.99, "plant", "AUTO_APPROVED"),
    (70, False, "plant", 0.90, "plant", "AUTO_APPROVED"),       # both limits inclusive
    (69, False, "plant", 0.99, "plant", "PENDING_REVIEW"),      # score just under
    (95, False, "plant", 0.85, "plant", "PENDING_REVIEW"),      # not confident enough
    (95, True, "plant", 0.99, "plant", "PENDING_REVIEW"),       # cheat flags win
    (20, False, "irrelevant", 0.99, "plant", "AUTO_REJECTED"),  # confidently not a plant
    (45, False, "irrelevant", 0.60, "plant", "PENDING_REVIEW"), # unsure: a teacher decides
    (10, False, "irrelevant", 0.70, "plant", "PENDING_REVIEW"), # low score alone never rejects "irrelevant"
    (30, False, "plant", 0.95, "plant", "AUTO_REJECTED"),       # very low score
    (95, False, "plant", 0.99, None, "PENDING_REVIEW"),         # challenge type unknown
    (95, False, "plant", 0.99, "water_body", "PENDING_REVIEW"), # model was not trained for it
])
def test_auto_decision_policy(score, needs_review, category, conf, expected_cat, decision):
    assert classifier._get_auto_decision(score, needs_review, category, conf, expected_cat) == decision


def test_bonus_multiplier():
    assert classifier._get_bonus_multiplier("Neem Tree (Azadirachta indica)", True) == 1.5
    assert classifier._get_bonus_multiplier("Neem Tree (Azadirachta indica)", False) == 1.2
    assert classifier._get_bonus_multiplier("Unknown", False) == 1.0
    assert classifier._get_bonus_multiplier(None, None) == 1.0


def test_irrelevant_category_scores_low():
    score = classifier._calculate_eco_score("irrelevant", 0.99, noisy_image())
    assert score["total"] < 40  # always auto-rejected


# ── Anti-cheat ───────────────────────────────────────────────────────────────

def test_blank_image_is_flagged():
    blank = Image.new("RGB", (640, 480), (128, 128, 128))
    cheat = detect_cheating(blank)
    assert cheat["is_suspicious"]
    assert cheat["confidence_penalty"] > 0


def test_natural_noise_is_not_flagged():
    assert not detect_cheating(noisy_image())["is_suspicious"]


def test_full_pipeline_on_blank_image_never_auto_approves():
    r = classifier.predict_image(Image.new("RGB", (640, 480), (128, 128, 128)), expected_category="plant")
    assert r["success"]
    assert r["autoDecision"] != "AUTO_APPROVED"


# ── API validation ───────────────────────────────────────────────────────────

def test_analyze_rejects_non_http_url():
    assert client.post("/analyze", json={"imageUrl": "file:///etc/passwd"}).status_code == 422


def test_analyze_returns_422_when_image_cannot_be_downloaded():
    res = client.post("/analyze", json={"imageUrl": "http://127.0.0.1:9/missing.jpg"})
    assert res.status_code == 422


@pytest.mark.parametrize("decision,expected_cat,must_contain", [
    ("AUTO_APPROVED", "plant", "verified"),
    ("AUTO_REJECTED", "plant", "try again"),
    ("PENDING_REVIEW", None, "teacher"),
    ("PENDING_REVIEW", "plant", "teacher"),
])
def test_reason_matches_decision(decision, expected_cat, must_contain):
    reason = classifier._generate_reason(decision, "plant", 80, None, False, expected_cat)
    assert must_contain in reason
    if decision != "AUTO_APPROVED":
        assert "Great eco-action" not in reason
