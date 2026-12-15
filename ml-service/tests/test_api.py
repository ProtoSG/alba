import pytest
from fastapi.testclient import TestClient

from app.main import app

VALID = dict(sex="female", age=21, semester=5, health_sciences=True, lives_with="family",
             works=False, income_reduction=False, perceived_ses=3, pss4=8,
             sleep_hours=7.0, sleep_quality=3, social_support=15)
FEATURES = list(VALID)


@pytest.fixture(scope="module")
def client():
    with TestClient(app) as c:
        yield c


def test_health(client):
    r = client.get("/health")
    assert r.status_code == 200
    body = r.json()
    assert body["status"] == "ok" and isinstance(body["model_version"], str)


def test_predict_shape(client):
    r = client.post("/predict", json=VALID)
    assert r.status_code == 200
    b = r.json()
    assert set(b) == {"probability", "positive", "threshold", "eligible", "model_version", "algorithm"}
    assert 0.0 <= b["probability"] <= 1.0
    assert b["positive"] == (b["probability"] >= b["threshold"])
    assert isinstance(b["eligible"], bool)


def test_predict_is_monotone_in_risk_drivers(client):
    low = client.post("/predict", json={**VALID, "pss4": 1, "sleep_hours": 8.5, "sleep_quality": 4,
                                        "social_support": 20}).json()["probability"]
    high = client.post("/predict", json={**VALID, "pss4": 15, "sleep_hours": 4.5, "sleep_quality": 1,
                                         "social_support": 5}).json()["probability"]
    assert high > low


@pytest.mark.parametrize("field,value", [
    ("sex", "x"), ("age", 17), ("age", 81), ("semester", 0), ("semester", 11),
    ("lives_with", "mars"), ("perceived_ses", 0), ("perceived_ses", 6), ("pss4", -1),
    ("pss4", 17), ("sleep_hours", -0.5), ("sleep_hours", 16.5), ("sleep_quality", 0),
    ("sleep_quality", 5), ("social_support", 2), ("social_support", 22),
])
def test_out_of_range_is_422(client, field, value):
    assert client.post("/predict", json={**VALID, field: value}).status_code == 422


@pytest.mark.parametrize("field", FEATURES)
def test_missing_field_is_422(client, field):
    body = {k: v for k, v in VALID.items() if k != field}
    assert client.post("/predict", json=body).status_code == 422


@pytest.mark.parametrize("extra", [{"phq1": 1}, {"phq9": 2}, {"total_score": 12}, {"severity": "mild"}])
def test_clinical_or_unknown_fields_are_rejected(client, extra):
    assert client.post("/predict", json={**VALID, **extra}).status_code == 422


def test_model_info_has_no_phq_and_matches_contract(client):
    r = client.get("/model-info")
    assert r.status_code == 200
    meta = r.json()
    assert meta["features"] == FEATURES
    assert not any(f.startswith("phq") or "score" in f or "severity" in f for f in meta["features"])
    for key in ("algorithm", "model_version", "trained_at", "threshold", "eligible", "metrics",
                "n_samples", "prevalence", "model_sha256", "synthetic_data"):
        assert key in meta


def test_metrics_is_prometheus_text(client):
    client.post("/predict", json=VALID)
    r = client.get("/metrics")
    assert r.status_code == 200
    assert r.headers["content-type"].startswith("text/plain")
    assert "alba_ml_predict_requests_total" in r.text
    assert "alba_ml_predict_latency_seconds_bucket" in r.text
