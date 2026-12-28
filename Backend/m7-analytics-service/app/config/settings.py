from functools import lru_cache
from typing import Literal

from pydantic import SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file='.env', extra='ignore')
    database_url: str = 'mysql+pymysql://m7@127.0.0.1:3306/m7_analytics'
    app_host: str = '127.0.0.1'
    app_port: int = 8087
    api_root_path: str = '/m7'
    cors_origins: list[str] = ['http://localhost:5177', 'http://127.0.0.1:5177']
    auth_mode: Literal['dev', 'keycloak'] = 'dev'
    keycloak_issuer: str = 'http://localhost:8180/realms/ai-lab'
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
    rabbitmq_enabled: bool = False
    rabbitmq_host: str = 'localhost'
    rabbitmq_port: int = 5672
    rabbitmq_username: str = 'guest'
    rabbitmq_password: SecretStr = SecretStr('guest')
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
