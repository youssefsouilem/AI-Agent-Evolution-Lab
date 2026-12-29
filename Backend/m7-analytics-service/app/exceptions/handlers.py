import logging

from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pymongo.errors import PyMongoError

from app.config.database import IntegrityError
from starlette.exceptions import HTTPException

logger = logging.getLogger(__name__)


class AppError(Exception):
    def __init__(self, status, title, detail):
        self.status, self.title, self.detail = status, title, detail


def problem(request, status, title, detail):
    return JSONResponse(status_code=status, media_type='application/problem+json', content={
        'type': 'about:blank', 'title': title, 'status': status,
        'detail': detail, 'instance': request.url.path, 'error': title, 'message': detail,
    })


def register_handlers(app):
    @app.exception_handler(AppError)
    async def application_error(request, exc):
        return problem(request, exc.status, exc.title, exc.detail)

    @app.exception_handler(RequestValidationError)
    async def validation_error(request, exc):
        # Ne pas exposer les entrées originales dans les erreurs.
        fields = ', '.join('.'.join(map(str, error['loc'])) for error in exc.errors())
        return problem(request, 422, 'Données invalides', f'Vérifiez les champs : {fields}.')

    @app.exception_handler(HTTPException)
    async def http_error(request, exc):
        return problem(request, exc.status_code, 'Requête refusée', str(exc.detail))

    @app.exception_handler(IntegrityError)
    async def conflict(request, exc):
        return problem(request, 409, 'Conflit', 'Un identifiant ou une configuration existe déjà, ou une référence est invalide.')

    @app.exception_handler(PyMongoError)
    async def database_error(request, exc):
        logger.error('Erreur de stockage M7 : %s', type(exc).__name__)
        return problem(request, 503, 'Stockage indisponible', 'La base de données ne peut pas traiter la demande.')

    @app.exception_handler(Exception)
    async def unexpected_error(request, exc):
        logger.error('Erreur M7 : %s', type(exc).__name__)
        return problem(request, 500, 'Erreur interne', 'La demande n’a pas pu être traitée.')
