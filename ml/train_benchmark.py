"""Nested-CV benchmark and export of the Alba screening model (thesis section 10).

Data are SYNTHETIC unless a real dataset is supplied: results are not evidence of
performance. Everything is fitted inside training folds (Pipeline); no SMOTE.

Protocol
  * outer RepeatedStratifiedKFold 5x3 (15 evaluations); inner StratifiedKFold(3)
    chooses hyperparameters (AUC-ROC) and the decision threshold;
  * threshold = maximum specificity among thresholds with sensitivity >= 0.75,
    computed on the inner out-of-fold predictions, applied to the outer test fold;
  * Tabla 11 search spaces (LR grid 8; RF and XGBoost randomized, 30 draws);
  * baselines without learning: always-positive and prevalence-random;
  * Nadeau-Bengio corrected resampled t-test for pairwise AUC comparisons;
  * selection rules 1-4, then final refit on all data and export of
    ``modelo.joblib`` + ``metadata.json`` (contract C1).
"""
from __future__ import annotations

import argparse
import hashlib
import json
from datetime import datetime, timezone
from pathlib import Path

import joblib
import numpy as np
import pandas as pd
from joblib import Parallel, delayed
from scipy import stats
from sklearn.base import clone
from sklearn.compose import ColumnTransformer
from sklearn.ensemble import RandomForestClassifier
from sklearn.impute import SimpleImputer
from sklearn.inspection import permutation_importance
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import brier_score_loss, roc_auc_score, roc_curve
from sklearn.model_selection import ParameterGrid, ParameterSampler, RepeatedStratifiedKFold, StratifiedKFold
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder, StandardScaler
from xgboost import XGBClassifier

from features import CATEGORICAL, FEATURES, LABEL, NUMERIC, build_feature_matrix

HERE = Path(__file__).resolve().parent
SEED = 42
MODEL_VERSION = "1.1.0-synthetic"  # bump on every retrain: the backend records each version once (RF13)
MIN_SENSITIVITY_THRESHOLD = 0.75   # threshold rule
MIN_SENSITIVITY, MIN_AUC = 0.70, 0.70   # RNF06 eligibility
SIMPLICITY_MARGIN = 0.02
SIMPLICITY_ORDER = ["logistic_regression", "random_forest", "xgboost"]
METRICS = ["sensitivity", "auc", "specificity", "precision", "f1", "brier", "accuracy"]
TOP_EXPECTED = {"sleep": {"sleep_hours", "sleep_quality"}, "stress": {"pss4"}, "support": {"social_support"}}


# ----------------------------------------------------------------------------- pipelines
def _preprocessor(scale: bool) -> ColumnTransformer:
    num_steps = [("impute", SimpleImputer(strategy="median"))]
    if scale:  # StandardScaler only for logistic regression
        num_steps.append(("scale", StandardScaler()))
    return ColumnTransformer([
        ("num", Pipeline(num_steps), NUMERIC),
        ("cat", Pipeline([("impute", SimpleImputer(strategy="most_frequent")),
                          ("onehot", OneHotEncoder(handle_unknown="ignore"))]), CATEGORICAL),
    ])


def make_pipeline(algorithm: str) -> Pipeline:
    if algorithm == "logistic_regression":
        est = LogisticRegression(max_iter=2000, random_state=SEED)
    elif algorithm == "random_forest":
        est = RandomForestClassifier(random_state=SEED, n_jobs=1)
    elif algorithm == "xgboost":
        est = XGBClassifier(eval_metric="logloss", random_state=SEED, n_jobs=1, tree_method="hist")
    else:
        raise ValueError(algorithm)
    return Pipeline([("prep", _preprocessor(algorithm == "logistic_regression")), ("model", est)])


def candidates(algorithm: str, y_train: np.ndarray, n_draws: int, seed: int) -> list[dict]:
    """Tabla 11 spaces. Prevalence < 25 % => class weights only (no SMOTE)."""
    prevalence = float(np.mean(y_train))
    ratio = float((1 - prevalence) / max(prevalence, 1e-9))
    low_prev = prevalence < 0.25
    cw = ["balanced"] if low_prev else [None, "balanced"]
    if algorithm == "logistic_regression":
        space = {"model__C": [0.01, 0.1, 1, 10], "model__class_weight": cw}
        return list(ParameterGrid(space))
    if algorithm == "random_forest":
        space = {"model__n_estimators": [200, 500], "model__max_depth": [3, 5, 8, None],
                 "model__min_samples_leaf": [1, 3, 5, 10], "model__max_features": ["sqrt", 0.5],
                 "model__class_weight": cw}
    else:
        space = {"model__n_estimators": [100, 300], "model__max_depth": [2, 3, 4],
                 "model__learning_rate": [0.03, 0.1], "model__subsample": [0.7, 1.0],
                 "model__colsample_bytree": [0.7, 1.0], "model__min_child_weight": [1, 5],
                 "model__reg_lambda": [1, 10],
                 "model__scale_pos_weight": [ratio] if low_prev else [1.0, ratio]}
    return list(ParameterSampler(space, n_iter=n_draws, random_state=seed))


# ----------------------------------------------------------------------------- threshold
def choose_threshold(y: np.ndarray, p: np.ndarray, min_sens: float = MIN_SENSITIVITY_THRESHOLD) -> float:
    """Max specificity among thresholds with sensitivity >= min_sens (positive = p >= t)."""
    fpr, tpr, thr = roc_curve(y, p)
    ok = (tpr >= min_sens) & np.isfinite(thr)
    if not ok.any():
        return float(np.min(p))
    spec = 1 - fpr
    idx = np.where(ok)[0]
    best = idx[np.argmax(spec[idx] + 1e-12 * thr[idx])]  # ties -> higher threshold
    return float(thr[best])


def tune(algorithm: str, X: pd.DataFrame, y: np.ndarray, n_draws: int, seed: int):
    """Inner CV (3 folds): best params by mean AUC and threshold from OOF predictions."""
    cands = candidates(algorithm, y, n_draws, seed)
    skf = StratifiedKFold(n_splits=3, shuffle=True, random_state=seed)
    folds = list(skf.split(X, y))
    best = None
    for params in cands:
        oof = np.zeros(len(y))
        aucs = []
        for tr, va in folds:
            pipe = make_pipeline(algorithm).set_params(**params)
            pipe.fit(X.iloc[tr], y[tr])
            oof[va] = pipe.predict_proba(X.iloc[va])[:, 1]
            aucs.append(roc_auc_score(y[va], oof[va]))
        score = float(np.mean(aucs))
        if best is None or score > best[0]:
            best = (score, params, oof.copy())
    _, params, oof = best
    final = make_pipeline(algorithm).set_params(**params).fit(X, y)
    return final, params, choose_threshold(y, oof), best[0]


# ----------------------------------------------------------------------------- metrics
def fold_metrics(y: np.ndarray, p: np.ndarray, thr: float, auc: float | None = None) -> dict:
    pred = (p >= thr).astype(int)
    tp = int(((pred == 1) & (y == 1)).sum()); tn = int(((pred == 0) & (y == 0)).sum())
    fp = int(((pred == 1) & (y == 0)).sum()); fn = int(((pred == 0) & (y == 1)).sum())
    sens = tp / (tp + fn) if tp + fn else 0.0
    spec = tn / (tn + fp) if tn + fp else 0.0
    prec = tp / (tp + fp) if tp + fp else 0.0
    f1 = 2 * prec * sens / (prec + sens) if prec + sens else 0.0
    if auc is None:
        auc = roc_auc_score(y, p) if len(np.unique(p)) > 1 else 0.5
    return {"sensitivity": sens, "auc": float(auc), "specificity": spec, "precision": prec,
            "f1": f1, "brier": float(brier_score_loss(y, p)), "accuracy": (tp + tn) / len(y),
            "cm": [[tn, fp], [fn, tp]], "threshold": float(thr)}


GRID = np.linspace(0, 1, 101)


def _outer_fold(i, tr, te, X, y, n_draws, perm_repeats):
    seed = SEED + i
    Xtr, ytr, Xte, yte = X.iloc[tr], y[tr], X.iloc[te], y[te]
    out = {"fold": i, "models": {}}
    for alg in SIMPLICITY_ORDER:
        pipe, params, thr, _ = tune(alg, Xtr, ytr, n_draws, seed)
        p = pipe.predict_proba(Xte)[:, 1]
        m = fold_metrics(yte, p, thr)
        fpr, tpr, _ = roc_curve(yte, p)
        m["tpr_grid"] = np.interp(GRID, fpr, tpr).tolist()
        imp = permutation_importance(pipe, Xte, yte, scoring="roc_auc", n_repeats=perm_repeats,
                                     random_state=seed, n_jobs=1)
        m["importance"] = dict(zip(FEATURES, imp.importances_mean.tolist()))
        out["models"][alg] = m
    # baselines without learning (no training signal except train prevalence)
    prev = float(ytr.mean())
    rng = np.random.default_rng(seed)
    out["models"]["baseline_always_positive"] = fold_metrics(yte, np.ones(len(yte)), 0.5, auc=0.5)
    pr_pred = rng.random(len(yte)) < prev
    m = fold_metrics(yte, np.full(len(yte), prev), 2.0, auc=0.5)  # constant score for AUC/Brier
    tp = int((pr_pred & (yte == 1)).sum()); fp = int((pr_pred & (yte == 0)).sum())
    fn = int((~pr_pred & (yte == 1)).sum()); tn = int((~pr_pred & (yte == 0)).sum())
    m.update(sensitivity=tp / max(tp + fn, 1), specificity=tn / max(tn + fp, 1),
             precision=tp / max(tp + fp, 1), cm=[[tn, fp], [fn, tp]],
             accuracy=(tp + tn) / len(yte))
    s, pr_ = m["sensitivity"], m["precision"]
    m["f1"] = 2 * s * pr_ / (s + pr_) if s + pr_ else 0.0
    out["models"]["baseline_prevalence_random"] = m
    return out


def summarize(values: list[float], rng: np.random.Generator, n_boot: int = 2000) -> dict:
    v = np.asarray(values, float)
    boots = rng.choice(v, size=(n_boot, len(v)), replace=True).mean(axis=1)
    return {"mean": float(v.mean()), "sd": float(v.std(ddof=1)),
            "ci95": [float(np.percentile(boots, 2.5)), float(np.percentile(boots, 97.5))]}


def nadeau_bengio(a: list[float], b: list[float], n_train: int, n_test: int) -> dict:
    """Corrected resampled t-test (Nadeau & Bengio, 2003) on per-fold differences."""
    d = np.asarray(a) - np.asarray(b)
    k = len(d)
    var = d.var(ddof=1)
    if var == 0:
        return {"mean_diff": float(d.mean()), "t": 0.0, "p": 1.0}
    t = d.mean() / np.sqrt((1 / k + n_test / n_train) * var)
    return {"mean_diff": float(d.mean()), "t": float(t), "p": float(2 * stats.t.sf(abs(t), k - 1))}


def select_model(summary: dict) -> dict:
    """Rules 1-4. summary[alg][metric]['mean']; returns {algorithm, eligible}."""
    algs = [a for a in SIMPLICITY_ORDER if a in summary]
    ok = [a for a in algs if summary[a]["sensitivity"]["mean"] >= MIN_SENSITIVITY
          and summary[a]["auc"]["mean"] >= MIN_AUC]
    eligible = bool(ok)
    pool = ok if ok else algs
    auc = {a: summary[a]["auc"]["mean"] for a in pool}
    top = max(auc.values())
    leaders = [a for a in pool if abs(auc[a] - top) < 1e-9]
    leader = min(leaders, key=lambda a: summary[a]["brier"]["mean"])          # rule 4
    near = [a for a in pool if auc[a] >= auc[leader] - SIMPLICITY_MARGIN]
    winner = min(near, key=SIMPLICITY_ORDER.index)                             # rule 3
    return {"algorithm": winner, "eligible": eligible}


# ----------------------------------------------------------------------------- plots
def make_plots(out_dir: Path, summary: dict, roc: dict) -> None:
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt

    fig, ax = plt.subplots(figsize=(6, 5))
    for alg, tprs in roc.items():
        mean = np.mean(tprs, axis=0)
        ax.plot(GRID, mean, label=f"{alg} (AUC {summary[alg]['auc']['mean']:.2f})")
    ax.plot([0, 1], [0, 1], "k--", label="baseline (chance)")
    ax.set(xlabel="1 - specificity", ylabel="sensitivity", title="Mean ROC over 15 outer folds (synthetic data)")
    ax.legend(loc="lower right", fontsize=8)
    fig.tight_layout(); fig.savefig(out_dir / "roc.png", dpi=130); plt.close(fig)

    fig, axes = plt.subplots(1, 2, figsize=(10, 4))
    names = list(summary)
    for ax, metric in zip(axes, ["sensitivity", "auc"]):
        means = [summary[n][metric]["mean"] for n in names]
        errs = [summary[n][metric]["sd"] for n in names]
        ax.bar(range(len(names)), means, yerr=errs, capsize=3)
        ax.axhline(0.70, color="r", ls="--", lw=1)
        ax.set_xticks(range(len(names)), [n.replace("_", "\n") for n in names], fontsize=7)
        ax.set(title=f"{metric} (mean +/- SD), red = 0.70", ylim=(0, 1.05))
    fig.tight_layout(); fig.savefig(out_dir / "comparison.png", dpi=130); plt.close(fig)


# ----------------------------------------------------------------------------- main
def parse_args(argv=None):
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--dataset", type=Path, default=HERE.parent / "dataset.csv")
    p.add_argument("--out-dir", type=Path, default=HERE / "results")
    p.add_argument("--model-dir", type=Path, default=HERE / "model")
    p.add_argument("--service-model-dir", type=Path, default=None,
                   help="second destination for the two model files (default: ../ml-service/model with the default --model-dir)")
    p.add_argument("--quick", action="store_true", help="fewer draws/repeats and rows (tests)")
    p.add_argument("--synthetic", type=lambda s: s.lower() != "false", default=True,
                   help="mark the data as synthetic in metadata (default true)")
    a = p.parse_args(argv)
    if a.service_model_dir is None and a.model_dir == HERE / "model":
        a.service_model_dir = HERE.parent / "ml-service" / "model"   # default deployment copy
    return a


def run(argv=None) -> dict:
    a = parse_args(argv)
    df = pd.read_csv(a.dataset)
    if a.quick and len(df) > 500:
        df = df.sample(500, random_state=SEED).reset_index(drop=True)
    X, y = build_feature_matrix(df), df[LABEL].to_numpy(int)   # PHQ columns dropped here
    prevalence = float(y.mean())
    n_draws, repeats, perm_rep = (4, 1, 2) if a.quick else (30, 3, 5)
    cv = RepeatedStratifiedKFold(n_splits=5, n_repeats=repeats, random_state=SEED)
    splits = list(cv.split(X, y))
    print(f"n={len(y)} prevalence={prevalence:.3f} outer folds={len(splits)} draws={n_draws}")

    res = Parallel(n_jobs=-1)(delayed(_outer_fold)(i, tr, te, X, y, n_draws, perm_rep)
                              for i, (tr, te) in enumerate(splits))
    names = list(res[0]["models"])
    rng = np.random.default_rng(SEED)
    summary = {n: {m: summarize([r["models"][n][m] for r in res], rng) for m in METRICS} for n in names}
    learned = {n: summary[n] for n in SIMPLICITY_ORDER}
    cms = {n: np.sum([r["models"][n]["cm"] for r in res], axis=0).tolist() for n in names}
    n_test = len(splits[0][1]); n_train = len(splits[0][0])
    pairs = {}
    for i, n1 in enumerate(SIMPLICITY_ORDER):
        for n2 in SIMPLICITY_ORDER[i + 1:]:
            pairs[f"{n1} vs {n2}"] = nadeau_bengio(
                [r["models"][n1]["auc"] for r in res], [r["models"][n2]["auc"] for r in res], n_train, n_test)
    choice = select_model(learned)
    winner = choice["algorithm"]

    importance = {n: dict(sorted(
        {f: float(np.mean([r["models"][n]["importance"][f] for r in res])) for f in FEATURES}.items(),
        key=lambda kv: -kv[1])) for n in SIMPLICITY_ORDER}
    top5 = list(importance[winner])[:5]
    if not all(any(f in top5 for f in grp) for grp in TOP_EXPECTED.values()):
        print(f"WARNING: sleep, stress and social support are not all among the top predictors "
              f"of {winner} ({top5}); check for data leakage or a data-generation problem.")

    # Final refit on all data: inner CV for hyperparameters and threshold.
    finals = {}
    for alg in SIMPLICITY_ORDER:
        finals[alg] = tune(alg, X, y, n_draws, SEED)
    pipe, params, threshold, inner_auc = finals[winner]
    lr_pipe = finals["logistic_regression"][0]
    lr_coef = dict(zip(lr_pipe[:-1].get_feature_names_out().tolist(), lr_pipe[-1].coef_[0].tolist()))
    lr_coef = dict(sorted(lr_coef.items(), key=lambda kv: -abs(kv[1])))

    a.model_dir.mkdir(parents=True, exist_ok=True)
    a.out_dir.mkdir(parents=True, exist_ok=True)
    for old in ("model.joblib", "model_meta.json"):
        (a.model_dir / old).unlink(missing_ok=True)
    joblib.dump(pipe, a.model_dir / "modelo.joblib")
    sha = hashlib.sha256((a.model_dir / "modelo.joblib").read_bytes()).hexdigest()
    meta = {
        "algorithm": winner, "model_version": MODEL_VERSION,
        "trained_at": datetime.now(timezone.utc).replace(microsecond=0).isoformat(),
        "features": list(FEATURES), "threshold": float(threshold), "eligible": choice["eligible"],
        "metrics": {n: {m: learned[n][m] for m in METRICS} for n in SIMPLICITY_ORDER},
        "n_samples": int(len(y)), "prevalence": prevalence, "model_sha256": sha,
        "synthetic_data": bool(a.synthetic),
    }
    (a.model_dir / "metadata.json").write_text(json.dumps(meta, indent=2))
    if a.service_model_dir:
        a.service_model_dir.mkdir(parents=True, exist_ok=True)
        for old in ("model.joblib", "model_meta.json"):
            (a.service_model_dir / old).unlink(missing_ok=True)
        for f in ("modelo.joblib", "metadata.json"):
            (a.service_model_dir / f).write_bytes((a.model_dir / f).read_bytes())

    roc = {n: [r["models"][n]["tpr_grid"] for r in res] for n in SIMPLICITY_ORDER}
    make_plots(a.out_dir, learned, roc)
    results = {
        "synthetic_data": bool(a.synthetic), "quick": a.quick, "n_samples": int(len(y)),
        "prevalence": prevalence, "outer_evaluations": len(splits), "n_draws": n_draws,
        "metrics": summary, "confusion_matrices_summed_over_folds": cms,
        "nadeau_bengio_auc": pairs, "selection": {**choice, "rules": "eligible(sens>=.70,auc>=.70) > AUC > simpler within .02 > Brier"},
        "final_model": {"algorithm": winner, "params": {k: (None if v is None else v) for k, v in params.items()},
                        "threshold": float(threshold), "inner_cv_auc": inner_auc},
        "interpretability": {"permutation_importance_auc_drop": importance,
                             "logistic_regression_standardized_coefficients": lr_coef},
    }
    (a.out_dir / "metrics.json").write_text(json.dumps(results, indent=2, default=str))
    _print_table(summary, choice, threshold)
    return meta


def _print_table(summary: dict, choice: dict, threshold: float) -> None:
    print(f"{'model':30s}" + "".join(f"{m[:6]:>16s}" for m in METRICS))
    for n, s in summary.items():
        print(f"{n:30s}" + "".join(f"{s[m]['mean']:>9.3f}+-{s[m]['sd']:.2f}" for m in METRICS))
    print(f"selected: {choice['algorithm']} eligible={choice['eligible']} threshold={threshold:.4f}")


if __name__ == "__main__":
    run()
