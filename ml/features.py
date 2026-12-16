"""Single source of truth for the model input contract (C1, thesis Tabla 10).

The 12 predictors are non-clinical. PHQ-9 items, the total score and the
severity are NEVER predictors: they are only used (offline, in the synthetic
generator) to derive the label ``label_phq9_ge10``.
"""
from __future__ import annotations

import pandas as pd

LABEL = "label_phq9_ge10"
PHQ_ITEMS = [f"phq{i}" for i in range(1, 10)]

# Ordered, exactly as in contract C1.
FEATURES = [
    "sex", "age", "semester", "health_sciences", "lives_with", "works",
    "income_reduction", "perceived_ses", "pss4", "sleep_hours",
    "sleep_quality", "social_support",
]
CATEGORICAL = ["sex", "lives_with"]
NUMERIC = [f for f in FEATURES if f not in CATEGORICAL]
BOOLEAN = ["health_sciences", "works", "income_reduction"]

SEX_VALUES = ["female", "male", "prefer_not_to_say"]
LIVES_WITH_VALUES = ["alone", "family", "others"]

# Substrings that must never appear in a predictor name.
FORBIDDEN_SUBSTRINGS = ("phq", "total", "score", "severity", "label")


def build_feature_matrix(df: pd.DataFrame) -> pd.DataFrame:
    """Return only the 12 C1 predictors, in order (booleans as 0/1).

    Any other column (PHQ-9 items, label, totals, severity) is dropped.
    """
    missing = [c for c in FEATURES if c not in df.columns]
    if missing:
        raise ValueError(f"missing predictor columns: {missing}")
    X = df[FEATURES].copy()
    for c in BOOLEAN:
        X[c] = X[c].astype(int)
    leaked = [c for c in X.columns if any(s in c.lower() for s in FORBIDDEN_SUBSTRINGS)]
    if leaked:  # pragma: no cover - guarded by FEATURES
        raise ValueError(f"leaking columns in feature matrix: {leaked}")
    return X
