import logging
import asyncio
from contextlib import suppress
from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy import select, text

from app.config.database import Base, create_database
from app.config.migrations import migrate_sources
from app.config.settings import get_settings
from app.controllers.analytics_controller import router
from app.entities.models import AuditEvent, SourceConfig
from app.exceptions.handlers import AppError, register_handlers
from app.services.collection_service import CollectionService
from app.services.rabbit_consumer import AnomalyRabbitConsumer, ensure_m6_source


def create_app(settings=None):
    settings = settings or get_settings()
    engine, sessions = create_database(settings.database_url)

    @asynccontextmanager
    async def lifespan(app):
        migrate_sources(engine)
        Base.metadata.create_all(engine)
        with sessions() as db:
            if not db.scalar(select(SourceConfig.id).limit(1)) and not db.scalar(select(AuditEvent.id).limit(1)):
                db.add(SourceConfig(service='M4', endpoint='/api/events',
                                    event_types=['BATTLE_EVALUATED', 'SAFETY_TEST_COMPLETED'], enabled=True))
                db.commit()
        consumer = None
        if settings.rabbitmq_enabled:
            ensure_m6_source(sessions)
            consumer = AnomalyRabbitConsumer(settings, sessions)
            consumer.start()
        if settings.auth_mode == 'dev':
            logging.getLogger(__name__).warning('Authentification locale DEV active. Ne pas exposer ce service publiquement.')
        if settings.eureka_enabled:
            import py_eureka_client.eureka_client as eureka
            await eureka.init_async(eureka_server=settings.eureka_server_url, app_name='m7-analytics-service',
                                    instance_id=f'm7-analytics-service:{settings.service_host}:{settings.service_port}',
                                    instance_host=settings.service_host, instance_port=settings.service_port,
                                    health_check_url=f'http://{settings.service_host}:{settings.service_port}/health',
                                    status_page_url=f'http://{settings.service_host}:{settings.service_port}/info',
                                    home_page_url=f'http://{settings.service_host}:{settings.service_port}/',
                                    should_discover=False)
        task = asyncio.create_task(app.state.collector.run()) if settings.collection_enabled else None
        try:
            yield
        finally:
            if consumer:
                consumer.stop()
            if task:
                task.cancel()
                with suppress(asyncio.CancelledError):
                    await task
            if settings.eureka_enabled:
                import py_eureka_client.eureka_client as eureka
                await eureka.stop_async()
            engine.dispose()

    app = FastAPI(title='M7 — Analyse & Audit', version='1.0.0', lifespan=lifespan,
                  root_path=settings.api_root_path)
    app.state.settings, app.state.engine, app.state.sessions = settings, engine, sessions
    app.state.collector = CollectionService(settings, sessions)
    app.add_middleware(CORSMiddleware, allow_origins=settings.cors_origins,
                       allow_methods=['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'OPTIONS'],
                       allow_headers=['Authorization', 'Content-Type', 'X-Dev-User', 'X-Dev-Role'])
    register_handlers(app)
    app.include_router(router)

    # Atelier Actuator : équivalent Python de /actuator/info, sans secrets.
    @app.get('/info', tags=['Health'])
    def info():
        return {'app': {'name': 'm7-analytics-service', 'version': app.version,
                        'description': 'Analyse, audit et graphe de connaissances de la plateforme'}}

    @app.get('/health', tags=['Health'])
    def health():
        try:
            with engine.connect() as connection:
                connection.execute(text('SELECT 1'))
        except Exception:
            raise AppError(503, 'Base indisponible', 'La connexion de stockage M7 est indisponible.') from None
        ingestion = 'REST+RABBITMQ' if settings.rabbitmq_enabled else 'REST'
        return {'status': 'UP', 'service': 'm7-analytics-service', 'database': 'UP',
                'authMode': settings.auth_mode, 'ingestion': ingestion,
                'llmConfigured': bool(settings.llm_model and settings.llm_api_key.get_secret_value())}
    return app


app = create_app()
