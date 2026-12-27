# Vérification locale réalisée

- Tests backend : 27 réussis ; compilation et test frontend réussis.
- MySQL m7_analytics : stockage réel et compte dédié.
- Eureka M7 : présent et accessible.
- Accès API par Gateway /m7/api/audit : 200 avec jeton ; accès direct sans jeton : 401.
- Frontend : connexion Keycloak avec PKCE et compte ADMIN, tableau de bord, assistant et rapport enregistré vérifiés dans le navigateur.
- Collecte : 279 instantanés observés lors de la vérification, provenant de M1, M3 et M6.
- Graphe : 623 nœuds et 1364 relations observés lors de la vérification.
- Question réelle sur mission 77 : recherche KAG, exécution 26 et agents liés, réponse LLM avec citations autorisées.
- M2, M4 et M5 : indisponibles lors de ce test. Le code n'invente pas leurs données.

Ces résultats décrivent la machine locale au moment du test. Ils ne garantissent pas la disponibilité des services chez un autre membre.
Les comptes de validation, secrets et données de cette machine ne sont pas inclus dans l'archive.
La génération du LLM reste probabiliste ; contrôler les preuves et les limites de chaque réponse.
