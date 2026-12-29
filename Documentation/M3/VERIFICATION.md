# Vérification M3 après correction

La vérification Swagger la plus récente est décrite dans [VALIDATION-SWAGGER.md](VALIDATION-SWAGGER.md), avec les 24 opérations appelées et les limites de la vérification visuelle.

## Résultats de la vérification précédente

- 100 tests Java M3 : zéro échec et zéro erreur.
- 7 tests Gateway : zéro échec et zéro erreur.
- 78 tests Python réussis ; compilation frontend réussie.
- API publique utilisée : `http://localhost:8089/m3`.
- Sans JWT sur les API métier : 401. Le schéma OpenAPI est désormais public pour permettre le chargement de Swagger avant Authorize ; les paramètres d'administration restent réservés ADMIN.
- Swagger déclare le serveur `/m3` pour ses appels via la Gateway.
- CRUD réel avec JWT utilisateur : création 201, lecture 200, modification 200, suppression 204. La mission temporaire de ce test a été supprimée.

## Exécution réelle conservée pour la démonstration

Mission 83, exécution 28 : `COMPLETED`, publication `APPROVED`, métriques `MEASURED`, 308 jetons. Un agent M1 réel a produit une fonction Python d'addition. Le code généré n'a pas été exécuté dans un interpréteur pendant cette vérification.

L'interface `http://localhost:5174/executions/83` montre le résultat et l'approbation M6. Le contrôle M6 utilise ses règles déterministes (`RULE`), pas Isolation Forest.

Une interruption de M6 a été testée : publication en attente, résultat final non publié, erreur explicite. Après redémarrage de M6, le bouton « Vérifier avec M6 » a permis l'approbation. La notification de création de mission a été reçue dans EventLogging via RabbitMQ.

## Ce qui demande encore une configuration

Le parcours automatique nécessite un routeur M1 actif accessible au compte connecté ; il n'est pas validé pour tous les comptes. Les identifiants du routeur et sa version doivent être configurés. Le moteur avancé Isolation Forest dépend de M6. Voir [le guide de communication](COMMUNICATION-M3.md).

Docker est laissé à l'étudiante. Aucun fichier Docker n'a été modifié. Les corrections sont regroupées sur la branche dédiée feat/m3-m7-conformite-tp.
