from functools import lru_cache
from typing import Literal

from pydantic import SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file='.env', extra='ignore')
    # MongoDB (base officielle de M7). 'mongomock://nom' = fausse base en memoire, pour les tests.
    mongodb_uri: str = 'mongodb://localhost:27017'
    mongodb_database: str = 'm7_event_logging'
    # Ecoute RabbitMQ (communication asynchrone). M4 publie dans la file directe benchmarkQueue.
    rabbitmq_enabled: bool = False
    rabbitmq_host: str = 'localhost'
    rabbitmq_port: int = 5672
    rabbitmq_user: str = 'guest'
    rabbitmq_password: SecretStr = SecretStr('guest')
    rabbitmq_queues: str = 'benchmarkQueue'   # files directes a lire, separees par des virgules
    # M1 publie dans l'exchange topic `agent.events` : M7 cree sa propre file liee a cet exchange.
    rabbitmq_agent_exchange: str = 'agent.events'
    rabbitmq_agent_queue: str = 'm7.agent.events'
    rabbitmq_agent_routing_key: str = 'agent.#'
    rabbitmq_mission_exchange: str = 'mission.events'
    rabbitmq_mission_queue: str = 'm7.mission.events'
    rabbitmq_mission_routing_key: str = 'mission.#'
    # M5 publie dans l'exchange topic `m5.events` (cle = type d'evenement) : M7 cree aussi sa propre file.
    rabbitmq_optimization_exchange: str = 'm5.events'
    rabbitmq_optimization_queue: str = 'm7.optimization.events'
    # M2 publie dans l'exchange topic `m2.events` (outils MCP et permissions).
    rabbitmq_tool_exchange: str = 'm2.events'
    rabbitmq_tool_queue: str = 'm7.tool.events'
    app_host: str = '127.0.0.1'
    app_port: int = 8087
    api_root_path: str = '/m7'
    cors_origins: list[str] = ['http://localhost:5177', 'http://127.0.0.1:5177']
    auth_mode: Literal['dev', 'keycloak'] = 'dev'
    keycloak_issuer: str = 'http://localhost:8180/realms/ai-lab'
    # Adresse des cles de Keycloak. Vide = calculee avec keycloak_issuer. Dans Docker : host.docker.internal au lieu de localhost
    keycloak_jwks_url: str = ''
    keycloak_audience: str = 'm7-analytics-service'
    allow_history_delete: bool = False
    eureka_enabled: bool = False
    eureka_server_url: str = 'http://localhost:8761/eureka/'
    service_host: str = '127.0.0.1'
    service_port: int = 8087
    llm_base_url: str = 'https://api.openai.com/v1'
    llm_api_key: SecretStr = SecretStr('')
    llm_model: str = ''
    collection_enabled: bool = False
    collection_interval_seconds: int = 60
    service_client_id: str = ''
    service_client_secret: SecretStr = SecretStr('')
    rabbitmq_username: str = 'guest'
    rabbitmq_exchange: str = 'm6.events'
    rabbitmq_queue: str = 'm7.anomalies'
    rabbitmq_dead_letter_exchange: str = 'm6.events.dlx'
    rabbitmq_dead_letter_queue: str = 'm7.anomalies.dlq'
    upstream_urls: dict[str, str] = {
        'M1': 'http://127.0.0.1:8081', 'M2': 'http://127.0.0.1:8082',
        'M3': 'http://127.0.0.1:8083', 'M4': 'http://127.0.0.1:8084',
        'M5': 'http://127.0.0.1:8085', 'M6': 'http://127.0.0.1:8086',
    }


@lru_cache
def get_settings() -> Settings:
    return Settings()
