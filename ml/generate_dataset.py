"""Generate a SYNTHETIC dataset for the Alba depression-screening model.

WARNING: the data is synthetic. It is NOT real, NOT clinically valid and NOT
evidence of model performance. It only exercises the pipeline until real data
is collected after ethics-committee approval (thesis section 10).

Columns written to ../dataset.csv:
  * the 12 contract-C1 predictors (see features.py), snake_case, C1 ranges;
  * ``phq1``..``phq9`` (0-3): used ONLY to derive the label, never as predictors;
  * ``label_phq9_ge10``: 1 if the PHQ-9 sum >= 10.

Generating process (seed 42, 100 000 rows by default):
  predictors are drawn with realistic correlations (stress, sleep quality and
  sleep hours are related); a latent depressive burden is driven mainly by sleep
  (hours and quality), perceived stress (PSS-4) and low social support, with
  smaller contributions from the other variables; the nine PHQ-9 items are
  ordinal draws around that latent. A global shift is calibrated so that the
  prevalence of PHQ-9 >= 10 is about 30 %.
"""
from __future__ import annotations

import argparse
from pathlib import Path

import numpy as np
import pandas as pd

from features import LABEL, LIVES_WITH_VALUES, PHQ_ITEMS, SEX_VALUES

SEED = 42
N_ROWS = 100_000
TARGET_PREVALENCE = 0.30
ITEM_NOISE_SD = 1.0
LATENT_NOISE_SD = 1.0


def _z(x: np.ndarray) -> np.ndarray:
    return (x - x.mean()) / x.std()


def _predictors(n: int, rng: np.random.Generator) -> pd.DataFrame:
    sex = rng.choice(SEX_VALUES, size=n, p=[0.58, 0.38, 0.04])
    age = np.clip(np.round(rng.gamma(shape=9.0, scale=1.0, size=n) + 15), 18, 80).astype(int)
    semester = rng.integers(1, 11, size=n)
    health_sciences = rng.random(n) < 0.35
    lives_with = rng.choice(LIVES_WITH_VALUES, size=n, p=[0.1, 0.72, 0.18])
    works = rng.random(n) < (0.18 + 0.03 * (age - 18) / 10).clip(0, 0.6)
    income_reduction = rng.random(n) < 0.35
    perceived_ses = np.clip(np.round(rng.normal(3.0 - 0.4 * income_reduction, 0.9)), 1, 5).astype(int)

    stress_trait = rng.normal(0, 1, n) + 0.25 * income_reduction
    pss4 = np.clip(np.round(7.5 + 3.0 * stress_trait + rng.normal(0, 1.2, n)), 0, 16).astype(int)
    sleep_hours = np.clip(np.round(rng.normal(6.9 - 0.25 * stress_trait, 1.2), 1), 0, 16)
    sleep_quality = np.clip(
        np.round(2.6 - 0.35 * stress_trait + 0.25 * _z(sleep_hours) + rng.normal(0, 0.7, n)),
        1, 4).astype(int)  # 1 = very poor, 4 = very good
    social_support = np.clip(np.round(rng.normal(15.5, 3.6, n)), 3, 21).astype(int)
    return pd.DataFrame({
        "sex": sex, "age": age, "semester": semester,
        "health_sciences": health_sciences, "lives_with": lives_with, "works": works,
        "income_reduction": income_reduction, "perceived_ses": perceived_ses,
        "pss4": pss4, "sleep_hours": sleep_hours, "sleep_quality": sleep_quality,
        "social_support": social_support,
    })


def _latent(X: pd.DataFrame, rng: np.random.Generator) -> np.ndarray:
    """Depressive burden: sleep, stress and (inverse) support dominate."""
    return (
        0.55 * _z(X["pss4"].to_numpy(float))
        - 0.40 * _z(X["sleep_hours"].to_numpy(float))
        - 0.30 * _z(X["sleep_quality"].to_numpy(float))
        - 0.45 * _z(X["social_support"].to_numpy(float))
        + 0.12 * (X["sex"] == "female").to_numpy(float)
        + 0.10 * X["income_reduction"].to_numpy(float)
        + 0.06 * X["works"].to_numpy(float)
        + 0.08 * (X["lives_with"] == "alone").to_numpy(float)
        - 0.05 * _z(X["perceived_ses"].to_numpy(float))
        - 0.03 * _z(X["age"].to_numpy(float))
        + rng.normal(0, LATENT_NOISE_SD, len(X))
    )


def _items(latent: np.ndarray, shift: float, noise: np.ndarray) -> np.ndarray:
    """Ordinal 0-3 items: item_j = digitize(latent + item noise + shift)."""
    cuts = np.array([0.0, 1.0, 2.2])
    # item 9 (self-harm) is rarer: higher cut-points via a lower offset
    offsets = np.array([0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, -0.9])
    raw = latent[:, None] + noise + shift + offsets[None, :]
    return np.digitize(raw, cuts)


def generate(n: int = N_ROWS, seed: int = SEED) -> pd.DataFrame:
    rng = np.random.default_rng(seed)
    X = _predictors(n, rng)
    latent = _latent(X, rng)
    noise = rng.normal(0, ITEM_NOISE_SD, size=(n, 9))
    # Calibrate the global shift by bisection so prevalence ~= TARGET_PREVALENCE.
    lo, hi = -6.0, 4.0
    for _ in range(50):
        mid = (lo + hi) / 2
        prev = (_items(latent, mid, noise).sum(axis=1) >= 10).mean()
        lo, hi = (mid, hi) if prev < TARGET_PREVALENCE else (lo, mid)
    items = _items(latent, (lo + hi) / 2, noise)
    df = X.copy()
    for j, col in enumerate(PHQ_ITEMS):
        df[col] = items[:, j]
    df[LABEL] = (items.sum(axis=1) >= 10).astype(int)
    for c in ("health_sciences", "works", "income_reduction"):
        df[c] = df[c].astype(int)
    return df


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--n", type=int, default=N_ROWS)
    p.add_argument("--seed", type=int, default=SEED)
    p.add_argument("--out", type=Path, default=Path(__file__).resolve().parent.parent / "dataset.csv")
    a = p.parse_args(argv)
    df = generate(a.n, a.seed)
    df.to_csv(a.out, index=False)
    print(f"wrote {a.out} shape={df.shape} prevalence={df[LABEL].mean():.3f} (SYNTHETIC data)")


if __name__ == "__main__":
    main()
