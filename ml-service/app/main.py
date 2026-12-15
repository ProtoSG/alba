"""Alba ML service (contract C1): estimation from the 12 non-clinical predictors.

The service never receives PHQ-9 items, scores or severity (extra fields are
rejected) and never decides the alert: it only returns a probability.
"""
import json
import os
import time
from contextlib import asynccontextmanager
from pathlib import Path
from typing import Literal

import joblib
import pandas as pd
from fastapi import FastAPI, HTTPException, Response
from prometheus_client import CONTENT_TYPE_LATEST, Counter, Histogram, generate_latest
from pydantic import BaseModel, ConfigDict, Field

state: dict = {}

PREDICT_REQUESTS = Counter("alba_ml_predict_requests_total", "Total /predict requests", ["status"])
PREDICT_LATENCY = Histogram(
    "alba_ml_predict_latency_seconds", "Latency of /predict",
    buckets=(0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1.0, 1.5, 2.0, 5.0))


@asynccontextmanager
async def lifespan(app: FastAPI):
    model_dir = Path(os.getenv("MODEL_DIR", "model"))
    state["model"] = joblib.load(model_dir / "modelo.joblib")
    state["meta"] = json.loads((model_dir / "metadata.json").read_text())
    yield
    state.clear()


app = FastAPI(title="Alba ML service", version="1.0.0", lifespan=lifespan)


class PredictRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    sex: Literal["female", "male", "prefer_not_to_say"]
    age: int = Field(ge=18, le=80)
    semester: int = Field(ge=1, le=10)
    health_sciences: bool
    lives_with: Literal["alone", "family", "others"]
    works: bool
    income_reduction: bool
    perceived_ses: int = Field(ge=1, le=5)
    pss4: int = Field(ge=0, le=16)
    sleep_hours: float = Field(ge=0, le=16)
    sleep_quality: int = Field(ge=1, le=4)
    social_support: int = Field(ge=3, le=21)


class PredictResponse(BaseModel):
    probability: float
    positive: bool
    threshold: float
    eligible: bool
    model_version: str
    algorithm: str


def _meta() -> dict:
    meta = state.get("meta")
    if meta is None:
        raise HTTPException(503, "model not loaded")
    return meta


@app.get("/health")
def health():
    return {"status": "ok", "model_version": _meta()["model_version"]}


@app.get("/model-info")
def model_info():
    return _meta()


@app.post("/predict", response_model=PredictResponse)
def predict(req: PredictRequest):
    start = time.perf_counter()
    try:
        meta = _meta()
        data = req.model_dump()
        # Input row in the metadata feature order (the contract); booleans as 0/1.
        row = {f: (int(data[f]) if isinstance(data[f], bool) else data[f]) for f in meta["features"]}
        probability = float(state["model"].predict_proba(pd.DataFrame([row], columns=meta["features"]))[0, 1])
        PREDICT_REQUESTS.labels("ok").inc()
        return PredictResponse(
            probability=probability, positive=probability >= meta["threshold"],
            threshold=meta["threshold"], eligible=meta["eligible"],
            model_version=meta["model_version"], algorithm=meta["algorithm"])
    except Exception:
        PREDICT_REQUESTS.labels("error").inc()
        raise
    finally:
        PREDICT_LATENCY.observe(time.perf_counter() - start)


@app.get("/metrics")
def metrics():
    return Response(generate_latest(), media_type=CONTENT_TYPE_LATEST)
