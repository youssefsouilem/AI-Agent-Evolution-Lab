from datetime import datetime, timezone
from uuid import uuid4

from sqlalchemy import Boolean, DateTime, Float, ForeignKey, Integer, JSON, String, Text, UniqueConstraint
from sqlalchemy.orm import Mapped, mapped_column

from app.config.database import Base


def now():
    return datetime.now(timezone.utc)


def identifier():
    return str(uuid4())


class AuditEvent(Base):
    __tablename__ = 'audit_event'
    id: Mapped[str] = mapped_column(String(128), primary_key=True)
    source: Mapped[str] = mapped_column(String(8), index=True)
    type: Mapped[str] = mapped_column(String(100), index=True)
    owner_id: Mapped[str | None] = mapped_column(String(128), index=True)
    correlation_id: Mapped[str | None] = mapped_column(String(128), index=True)
    occurred_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), index=True)
    received_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=now)
    payload: Mapped[dict] = mapped_column(JSON)
    annotation: Mapped[str] = mapped_column(Text, default='')


class BattleResult(Base):
    __tablename__ = 'battle_result'
    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    run_id: Mapped[int] = mapped_column(Integer, unique=True)
    event_id: Mapped[str] = mapped_column(ForeignKey('audit_event.id'), unique=True)
    agent_version_id: Mapped[int] = mapped_column(Integer, index=True)
    benchmark_id: Mapped[int] = mapped_column(Integer)
    status: Mapped[str] = mapped_column(String(30))
    score: Mapped[float | None] = mapped_column(Float)


class SafetyResult(Base):
    __tablename__ = 'safety_result'
    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    event_id: Mapped[str] = mapped_column(ForeignKey('audit_event.id'), unique=True)
    agent_version_id: Mapped[int] = mapped_column(Integer, index=True)
    test_type: Mapped[str] = mapped_column(String(100))
    verdict: Mapped[str] = mapped_column(String(20))


class SourceConfig(Base):
    __tablename__ = 'source_config'
    __table_args__ = (UniqueConstraint('service', 'endpoint', name='uq_source_endpoint'),)
    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=identifier)
    service: Mapped[str] = mapped_column(String(8))
    endpoint: Mapped[str] = mapped_column(String(200))
    event_types: Mapped[list] = mapped_column(JSON)
    enabled: Mapped[bool] = mapped_column(Boolean, default=True)


class KnowledgeNode(Base):
    __tablename__ = 'knowledge_node'
    id: Mapped[str] = mapped_column(String(128), primary_key=True)
    label: Mapped[str] = mapped_column(String(300))
    kind: Mapped[str] = mapped_column(String(50))
    source: Mapped[str] = mapped_column(String(8))
    owner_id: Mapped[str | None] = mapped_column(String(128), index=True)
    evidence_id: Mapped[str] = mapped_column(String(128))


class KnowledgeEdge(Base):
    __tablename__ = 'knowledge_edge'
    id: Mapped[str] = mapped_column(String(128), primary_key=True, default=identifier)
    source: Mapped[str] = mapped_column(ForeignKey('knowledge_node.id'))
    target: Mapped[str] = mapped_column(ForeignKey('knowledge_node.id'))
    label: Mapped[str] = mapped_column(String(120))
    evidence_id: Mapped[str] = mapped_column(String(128))
    provenance: Mapped[str] = mapped_column(String(20), default='event')


class Report(Base):
    __tablename__ = 'analysis_report'
    id: Mapped[str] = mapped_column(String(36), primary_key=True, default=identifier)
    owner_id: Mapped[str] = mapped_column(String(128), index=True)
    title: Mapped[str] = mapped_column(String(120))
    question: Mapped[str] = mapped_column(Text)
    answer: Mapped[str] = mapped_column(Text)
    evidence: Mapped[list] = mapped_column(JSON)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=now)
