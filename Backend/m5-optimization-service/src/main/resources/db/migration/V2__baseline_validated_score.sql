-- Score des réglages de départ sur les cas de validation (comparaison sur les mêmes questions).
ALTER TABLE best_configuration ADD COLUMN baseline_validated_score DOUBLE PRECISION;
