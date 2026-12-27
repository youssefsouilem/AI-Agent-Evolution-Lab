from typing import Literal

from fastapi import APIRouter, Depends, Query, Request, Response

from app.config.security import administrator, current_user, scope_owner
from app.controllers.dependencies import get_db
from app.dto.schemas import AnalysisDTO, AnnotationDTO, DeleteHistoryDTO, EventMessage, RelationDTO, ReportDTO, SourceDTO
from app.entities.models import KnowledgeEdge, Report, SourceConfig
from app.exceptions.handlers import AppError
from app.services.analysis_service import AnalysisService
from app.services.analytics_service import AnalyticsService, report_dict, source_dict
from app.services.event_service import EventService, event_dict
from app.services.graph_service import GraphService

router = APIRouter(prefix='/api', tags=['M7 Analytics'])
Scope = Literal['mine', 'platform']


@router.get('/collection/status')
def collection_status(request: Request, user=Depends(administrator)):
    collector = request.app.state.collector
    return {'running': collector.lock.locked(), 'enabled': request.app.state.settings.collection_enabled,
            'services': collector.results}


@router.post('/collection/sync')
async def collect_sources(request: Request, user=Depends(administrator)):
    return await request.app.state.collector.collect()


@router.get('/history')
def history(scope: Scope = 'mine', agentVersionId: int | None = Query(None, gt=0), limit: int = Query(500, ge=1, le=500),
            offset: int = Query(0, ge=0), user=Depends(current_user), db=Depends(get_db)):
    return AnalyticsService(db).history(scope_owner(scope, user), agentVersionId, limit=limit, offset=offset)


@router.get('/audit')
def audit(type: str | None = None, limit: int = Query(500, ge=1, le=500), offset: int = Query(0, ge=0),
          user=Depends(administrator), db=Depends(get_db)):
    return AnalyticsService(db).history(None, event_type=type, limit=limit, offset=offset)


@router.get('/compare')
def compare(a: int = Query(gt=0), b: int = Query(gt=0), scope: Scope = 'mine', user=Depends(current_user), db=Depends(get_db)):
    return AnalyticsService(db).compare(a, b, scope_owner(scope, user))


@router.get('/alerts')
def alerts(scope: Scope = 'mine', user=Depends(current_user), db=Depends(get_db)):
    return AnalyticsService(db).alerts(scope_owner(scope, user))


@router.post('/events', status_code=201)
def ingest(data: EventMessage, user=Depends(administrator), db=Depends(get_db)):
    event, created = EventService(db).ingest(data)
    db.commit()
    return {'created': created, 'event': event_dict(event)}


@router.patch('/audit/{event_id}/annotation', status_code=204)
def annotate(event_id: str, data: AnnotationDTO, user=Depends(administrator), db=Depends(get_db)):
    AnalyticsService(db).annotate(event_id, data, user)
    db.commit()
    return Response(status_code=204)


@router.delete('/history', status_code=204)
def remove_history(data: DeleteHistoryDTO, request: Request, user=Depends(administrator), db=Depends(get_db)):
    AnalyticsService(db).remove_history(data.eventIds, user, request.app.state.settings.allow_history_delete)
    db.commit()
    return Response(status_code=204)


@router.get('/sources')
def sources(user=Depends(administrator), db=Depends(get_db)):
    return [source_dict(item) for item in AnalyticsService(db).repo.sources()]


@router.post('/sources', status_code=201)
def create_source(data: SourceDTO, user=Depends(administrator), db=Depends(get_db)):
    result = AnalyticsService(db).save_source(data, user)
    db.commit()
    return result


@router.put('/sources/{identifier}')
def update_source(identifier: str, data: SourceDTO, user=Depends(administrator), db=Depends(get_db)):
    result = AnalyticsService(db).save_source(data, user, identifier)
    db.commit()
    return result


@router.delete('/sources/{identifier}', status_code=204)
def delete_source(identifier: str, user=Depends(administrator), db=Depends(get_db)):
    service = AnalyticsService(db)
    db.delete(service.repo.get(SourceConfig, identifier))
    service.audit_action(user, 'SOURCE_DELETED', {'sourceId': identifier})
    db.commit()
    return Response(status_code=204)


@router.get('/relations')
def relations(scope: Scope = 'mine', user=Depends(current_user), db=Depends(get_db)):
    return GraphService(db).read(scope_owner(scope, user))


@router.post('/relations', status_code=201)
def create_relation(data: RelationDTO, user=Depends(administrator), db=Depends(get_db)):
    identifier = GraphService(db).save(data)
    AnalyticsService(db).audit_action(user, 'RELATION_CREATED', {'relationId': identifier})
    db.commit()
    return {'id': identifier}


@router.put('/relations/{identifier}')
def update_relation(identifier: str, data: RelationDTO, user=Depends(administrator), db=Depends(get_db)):
    GraphService(db).save(data, identifier)
    AnalyticsService(db).audit_action(user, 'RELATION_UPDATED', {'relationId': identifier})
    db.commit()
    return {'id': identifier}


@router.delete('/relations/{identifier}', status_code=204)
def delete_relation(identifier: str, user=Depends(administrator), db=Depends(get_db)):
    service = AnalyticsService(db)
    edge = service.repo.get(KnowledgeEdge, identifier)
    if edge.provenance != 'manual':
        raise AppError(409, 'Relation issue d’un événement', 'Une preuve automatique ne peut pas être supprimée individuellement.')
    db.delete(edge)
    service.audit_action(user, 'RELATION_DELETED', {'relationId': identifier})
    db.commit()
    return Response(status_code=204)


@router.post('/relations/rebuild', status_code=204)
def rebuild(user=Depends(administrator), db=Depends(get_db)):
    GraphService(db).rebuild()
    AnalyticsService(db).audit_action(user, 'GRAPH_REBUILT', {})
    db.commit()
    return Response(status_code=204)


@router.post('/analysis')
async def analysis(data: AnalysisDTO, request: Request, user=Depends(current_user), db=Depends(get_db)):
    return await AnalysisService(db, request.app.state.settings).analyze(data.question, scope_owner(data.scope, user))


@router.get('/reports')
def reports(scope: Scope = 'mine', user=Depends(current_user), db=Depends(get_db)):
    return [report_dict(item) for item in AnalyticsService(db).repo.reports(scope_owner(scope, user))]


@router.post('/reports', status_code=201)
def create_report(data: ReportDTO, user=Depends(current_user), db=Depends(get_db)):
    result = AnalyticsService(db).save_report(data, user)
    db.commit()
    return result


@router.delete('/reports/{identifier}', status_code=204)
def delete_report(identifier: str, user=Depends(current_user), db=Depends(get_db)):
    item = AnalyticsService(db).repo.get(Report, identifier)
    if not user.admin and item.owner_id != user.subject:
        raise AppError(403, 'Accès refusé', 'Ce rapport appartient à un autre utilisateur.')
    db.delete(item)
    db.commit()
    return Response(status_code=204)
