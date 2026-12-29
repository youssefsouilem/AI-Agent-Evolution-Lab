from dataclasses import dataclass
from functools import lru_cache
import logging

import jwt
from jwt import PyJWKClient

from fastapi import Depends, Header, Request
from fastapi.security import HTTPBearer

from app.exceptions.handlers import AppError


@dataclass(frozen=True)
class Principal:
    subject: str
    admin: bool = False


def current_user(request: Request, x_dev_user: str | None = Header(default=None),
                 x_dev_role: str | None = Header(default=None),
                 _bearer=Depends(HTTPBearer(auto_error=False, scheme_name='KeycloakBearer'))) -> Principal:
    settings = request.app.state.settings
    if settings.auth_mode == 'keycloak':
        authorization = request.headers.get('Authorization', '')
        scheme, _, token = authorization.partition(' ')
        if scheme.lower() != 'bearer' or not token or len(token) > 20000:
            raise AppError(401, 'Authentification requise', 'Un jeton Keycloak valide est requis.')
        try:
            signing_key = key_client(settings.keycloak_jwks_url or certs_url(settings.keycloak_issuer)).get_signing_key_from_jwt(token)
            claims = jwt.decode(token, signing_key.key, algorithms=['RS256'],
                                issuer=settings.keycloak_issuer, audience=settings.keycloak_audience,
                                options={'require': ['exp', 'iat', 'iss', 'sub']})
            # Un ID token ne doit jamais remplacer un access token.
            if claims.get('typ') != 'Bearer':
                raise ValueError('access token requis')
            roles = claims.get('realm_access', {}).get('roles', [])
            if not isinstance(roles, list) or not isinstance(claims['sub'], str):
                raise ValueError('claims invalides')
            roles = {str(role).upper() for role in roles}
        except (jwt.PyJWTError, ValueError, TypeError, AttributeError, KeyError) as error:
            logging.getLogger(__name__).warning('Jeton M7 refusé : %s %s', type(error).__name__, getattr(error, 'claim', ''))
            raise AppError(401, 'Jeton refusé', 'Vérifiez la signature, l’expiration, le realm et l’audience du jeton.') from None
        if not roles.intersection({'USER', 'ADMIN'}):
            raise AppError(403, 'Rôle insuffisant', 'Le rôle USER ou ADMIN est requis.')
        return Principal(claims['sub'], 'ADMIN' in roles)
    # Identité de développement local uniquement. Aucun serveur d'authentification utilisé.
    if request.client.host not in {'127.0.0.1', '::1', 'localhost', 'testclient'}:
        raise AppError(403, 'Accès refusé', 'Le service M7 sans authentification est limité à la machine locale.')
    if not x_dev_user or len(x_dev_user) > 128:
        raise AppError(401, 'Identification locale requise', 'Envoyez X-Dev-User pour choisir votre espace local.')
    return Principal(x_dev_user, x_dev_role == 'ADMIN')


def certs_url(issuer):
    return issuer.rstrip('/') + '/protocol/openid-connect/certs'


@lru_cache(maxsize=4)
def key_client(url):
    return PyJWKClient(url, timeout=5,
                       cache_keys=True, lifespan=300)


def administrator(user: Principal = Depends(current_user)):
    if not user.admin:
        raise AppError(403, 'Accès refusé', 'Cette action est réservée à l’espace administrateur local.')
    return user


def scope_owner(scope, user):
    if scope == 'platform':
        if not user.admin:
            raise AppError(403, 'Accès refusé', 'Le périmètre global exige le rôle ADMIN.')
        return None
    return user.subject
