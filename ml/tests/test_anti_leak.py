"""Anti-leak tests (thesis 13.1 #7): PHQ-9 items/score/severity are never predictors."""
import json

import joblib
import pandas as pd

from features import FEATURES, FORBIDDEN_SUBSTRINGS, LABEL, build_feature_matrix
from generate_dataset import generate

C1_FEATURES = [
    "sex", "age", "semester", "health_sciences", "lives_with", "works",
    "income_reduction", "perceived_ses", "pss4", "sleep_hours",
    "sleep_quality", "social_support",
]
C1_METADATA_KEYS = {
    "algorithm", "model_version", "trained_at", "features", "threshold",
    "eligible", "metrics", "n_samples", "prevalence", "model_sha256",
    "synthetic_data",
}


def test_feature_list_is_exactly_c1():
    assert FEATURES == C1_FEATURES


def test_feature_names_have_no_leaking_substring():
    for name in FEATURES:
        assert not any(s in name.lower() for s in FORBIDDEN_SUBSTRINGS), name


def test_feature_matrix_drops_phq_label_and_everything_else():
    df = generate(300, seed=1)
    assert LABEL in df.columns and "phq1" in df.columns  # present in the raw data
    df["total_score"] = 99
    df["severity"] = "severe"
    X = build_feature_matrix(df)
    assert list(X.columns) == C1_FEATURES
    assert not any(c.startswith("phq") for c in X.columns)


def test_label_is_phq9_sum_threshold():
    df = generate(500, seed=2)
    total = df[[f"phq{i}" for i in range(1, 10)]].sum(axis=1)
    assert ((total >= 10).astype(int) == df[LABEL]).all()


def test_quick_training_exports_c1_metadata(tmp_path):
    from train_benchmark import run

    df = generate(500, seed=3)
    csv = tmp_path / "data.csv"
    df.to_csv(csv, index=False)
    meta = run(["--quick", "--dataset", str(csv), "--out-dir", str(tmp_path / "results"),
                "--model-dir", str(tmp_path / "model")])
    on_disk = json.loads((tmp_path / "model" / "metadata.json").read_text())
    assert set(on_disk) == C1_METADATA_KEYS
    assert on_disk == json.loads(json.dumps(meta))
    assert on_disk["features"] == C1_FEATURES
    assert on_disk["synthetic_data"] is True
    pipe = joblib.load(tmp_path / "model" / "modelo.joblib")
    assert list(pipe.feature_names_in_) == C1_FEATURES
    row = pd.DataFrame([{"sex": "female", "age": 20, "semester": 3, "health_sciences": 1,
                         "lives_with": "family", "works": 0, "income_reduction": 0,
                         "perceived_ses": 3, "pss4": 8, "sleep_hours": 7.0,
                         "sleep_quality": 3, "social_support": 15}])
    assert 0.0 <= pipe.predict_proba(row)[0, 1] <= 1.0
