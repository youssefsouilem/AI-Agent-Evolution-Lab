from enum import Enum
from typing import Optional
from pydantic import BaseModel, Field


class Severity(str, Enum):
    NONE = "NONE"
    MINOR = "MINOR"
    CRITICAL = "CRITICAL"


class AnomalyReason(str, Enum):
    NONE = "NONE"
    EXECUTION_FAILURE = "EXECUTION_FAILURE"
    HIGH_LATENCY = "HIGH_LATENCY"
    HIGH_TOKEN_USAGE = "HIGH_TOKEN_USAGE"
    EXCESSIVE_RETRIES = "EXCESSIVE_RETRIES"
    STATISTICAL_OUTLIER = "STATISTICAL_OUTLIER"


class DetectionSource(str, Enum):
    RULE = "RULE"
    ISOLATION_FOREST = "ISOLATION_FOREST"


class ScoreRequest(BaseModel):
    durationMs: int = Field(..., ge=0)
    tokensUsed: int = Field(..., ge=0)
    retryCount: int = Field(..., ge=0)


class ScoreResponse(BaseModel):
    anomalyScore: float
    thresholdScore: float
    outlier: bool
    modelVersion: str


class DetectRequest(BaseModel):
    """Même contrat que POST /api/anomalies/detect de M6 (Spring Boot)."""
    executionId: int
    durationMs: int = Field(..., ge=0)
    tokensUsed: int = Field(..., ge=0)
    retryCount: int = Field(0, ge=0)
    status: str = Field(..., description="COMPLETED | FAILED | ...")
    maxAttempts: Optional[int] = None
    timeoutMs: Optional[int] = None


class DetectResponse(BaseModel):
    executionId: int
    anomalyDetected: bool
    severity: Severity
    reason: AnomalyReason
    blocking: bool
    source: Optional[DetectionSource] = None
    anomalyScore: Optional[float] = None
