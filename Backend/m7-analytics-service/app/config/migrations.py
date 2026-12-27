from sqlalchemy import inspect, text


def migrate_sources(engine):
    # Préserver les configurations de la toute première version locale.
    inspector = inspect(engine)
    if 'source_config' not in inspector.get_table_names():
        return
    columns = {column['name'] for column in inspector.get_columns('source_config')}
    if 'queue' in columns and 'endpoint' not in columns:
        with engine.begin() as connection:
            connection.execute(text('ALTER TABLE source_config RENAME COLUMN queue TO endpoint'))
            connection.execute(text("UPDATE source_config SET endpoint = '/api/events'"))
