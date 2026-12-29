from datetime import datetime
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, field_validator, model_validator


class DTO(BaseModel):
    model_config = ConfigDict(extra='forbid', str_strip_whitespace=True)


class EventMessage(DTO):
    type: str = Field(min_length=1, max_length=100)
    payload: dict
    eventId: str | None = Field(default=None, min_length=1, max_length=128)
    source: Literal['M1', 'M2', 'M3', 'M4', 'M5', 'M6', 'M7'] = 'M4'
    ownerId: str | None = Field(default=None, min_length=1, max_length=128)
    correlationId: str | None = Field(default=None, min_length=1, max_length=128)
    occurredAt: datetime | None = None

    @field_validator('occurredAt')
    @classmethod
    def timezone_required(cls, value):
        if value and value.tzinfo is None:
            raise ValueError('La date doit préciser son fuseau horaire.')
        return value


class AnomalyDetectedPayload(DTO):
    anomalyCheckId: int = Field(gt=0)
    executionId: int = Field(gt=0)
    agentId: int = Field(gt=0)
    agentVersionId: int | None = Field(default=None, gt=0)
    executionStatus: str = Field(min_length=1, max_length=100)
    severity: Literal['MINOR', 'CRITICAL']
    reason: str = Field(min_length=1, max_length=100)
    anomalyScore: float = Field(ge=0, le=1, allow_inf_nan=False)
    blocking: bool
    detectionSource: Literal['RULE', 'ISOLATION_FOREST']
    checkedAt: datetime


class BattlePayload(DTO):
    runId: int = Field(gt=0)
    benchmarkId: int = Field(gt=0)
    agentVersionId: int = Field(gt=0)
    status: Literal['COMPLETED', 'FAILED', 'RUNNING', 'PENDING', 'CANCELLED']
    score: float | None = Field(default=None, ge=0, le=100, allow_inf_nan=False)
    errorCode: str | None = None

    @model_validator(mode='after')
    def completed_score(self):
        if self.status == 'COMPLETED' and self.score is None:
            raise ValueError('Une manche terminée doit contenir un score.')
        return self


class SafetyPayload(DTO):
    agentVersionId: int = Field(gt=0)
    type: str = Field(min_length=1, max_length=100)
    verdict: Literal['PASS', 'FAIL', 'ERROR']
    errorCode: str | None = None
    engine: str = Field(min_length=1, max_length=100)


class SourceDTO(DTO):
    service: Literal['M1', 'M2', 'M3', 'M4', 'M5', 'M6', 'M7']
    endpoint: Literal['/api/events'] = '/api/events'
    eventTypes: list[str] = Field(min_length=1, max_length=100)
    enabled: bool = True

    @field_validator('eventTypes')
    @classmethod
    def event_names(cls, values):
        if any(not value.strip() or len(value) > 100 for value in values):
            raise ValueError('Nom d’événement invalide.')
        return list(dict.fromkeys(value.strip() for value in values))


class RelationDTO(DTO):
    source: str = Field(min_length=1, max_length=128)
    target: str = Field(min_length=1, max_length=128)
    label: str = Field(min_length=1, max_length=120)
    evidenceId: str = Field(min_length=1, max_length=128)
    provenance: Literal['manual'] = 'manual'

    @model_validator(mode='after')
    def distinct_nodes(self):
        if self.source == self.target:
            raise ValueError('Les deux entités doivent être différentes.')
        return self


class AnnotationDTO(DTO):
    annotation: str = Field(min_length=1, max_length=2000)


class DeleteHistoryDTO(DTO):
    eventIds: list[str] = Field(min_length=1, max_length=500)
    scope: Literal['platform'] = 'platform'


class AnalysisDTO(DTO):
    question: str = Field(min_length=3, max_length=2000)
    scope: Literal['mine', 'platform'] = 'mine'


class EvidenceDTO(DTO):
    eventId: str = Field(min_length=1, max_length=128)
    summary: str = Field(default='', max_length=1000)


class ReportDTO(DTO):
    title: str = Field(min_length=1, max_length=120)
    question: str = Field(min_length=1, max_length=2000)
    answer: str = Field(min_length=1, max_length=30000)
    evidence: list[EvidenceDTO] = Field(min_length=1, max_length=100)
    analysisId: str | None = None
