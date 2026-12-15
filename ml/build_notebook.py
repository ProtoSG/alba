"""Build benchmark.ipynb (self-contained, Colab-ready) from the project sources.

The notebook embeds features.py, generate_dataset.py and train_benchmark.py so it
runs the exact same pipeline as the repository. Versions are pinned in the first
cell (taken from the environment that builds the notebook).
"""
import re
from importlib import metadata
from pathlib import Path

import nbformat as nbf

HERE = Path(__file__).resolve().parent
md, code = nbf.v4.new_markdown_cell, nbf.v4.new_code_cell
PINNED = ["numpy", "pandas", "scikit-learn", "scipy", "xgboost", "joblib", "matplotlib"]


def embed(name: str) -> str:
    """Source of a module without its CLI guard and local imports."""
    src = (HERE / name).read_text()
    src = src.split('\nif __name__ == "__main__":')[0]
    src = re.sub(r"^from (features|generate_dataset) import .*\n", "", src, flags=re.M)
    src = re.sub(r"^from __future__ import annotations\n", "", src, flags=re.M)
    src = src.replace("HERE = Path(__file__).resolve().parent", "HERE = Path.cwd()")
    return src


pins = " ".join(f"{p}=={metadata.version(p)}" for p in PINNED)
cells = [
    md("""# Alba screening model: LR vs Random Forest vs XGBoost (nested CV)

**WARNING: the data are SYNTHETIC. Results are NOT evidence of performance.**
Protocol (thesis section 10): outer RepeatedStratifiedKFold 5x3, inner 3-fold for
hyperparameters (AUC-ROC) and threshold (max specificity with sensitivity >= 0.75),
Tabla 11 search spaces, baselines without learning, Nadeau-Bengio test, selection rules 1-4.
PHQ-9 items are used only to derive the label, never as predictors.
If `dataset.csv` is not in the working directory it is generated inline (seed 42)."""),
    code(f"# Versions pinned for reproducibility (run once; restart runtime if asked)\n%pip install -q {pins}"),
    code("SEED = 42  # fixed seed for generation and every split\nQUICK = False  # True for a fast smoke run"),
    code(embed("features.py")),
    code(embed("generate_dataset.py")),
    code(embed("train_benchmark.py")),
    code("""import os
if not os.path.exists("dataset.csv"):
    generate().to_csv("dataset.csv", index=False)
    print("dataset.csv not found: generated inline (synthetic)")
args = ["--dataset", "dataset.csv", "--out-dir", "results", "--model-dir", "model_out"] + (["--quick"] if QUICK else [])
meta = run(args)"""),
    code("""import json
from IPython.display import Image, display
print(json.dumps({k: v for k, v in meta.items() if k != "metrics"}, indent=2))
display(Image("results/roc.png")); display(Image("results/comparison.png"))"""),
    code("""res = json.load(open("results/metrics.json"))
print("Nadeau-Bengio AUC comparisons:", json.dumps(res["nadeau_bengio_auc"], indent=2))
print("Permutation importance (winner):", list(res["interpretability"]["permutation_importance_auc_drop"][meta["algorithm"]].items())[:6])
print("LR standardized coefficients:", list(res["interpretability"]["logistic_regression_standardized_coefficients"].items())[:6])"""),
]

nb = nbf.v4.new_notebook(cells=cells)
nb.metadata["kernelspec"] = {"name": "python3", "display_name": "Python 3", "language": "python"}
nbf.validate(nb)
nbf.write(nb, HERE / "benchmark.ipynb")
print("wrote benchmark.ipynb")
