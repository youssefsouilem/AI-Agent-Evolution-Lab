"""Test de cohérence à montrer dans la démo / le rapport."""
import sys
from pathlib import Path

sys.path.append(str(Path(__file__).resolve().parent.parent))
from app.model import model_service  # noqa: E402

CASES = {
    "normal": (2400, 850, 0),
    "lent": (15000, 900, 0),
    "pic de tokens": (2500, 9000, 0),
    "combinaison étrange": (12000, 8000, 4),
}

if not model_service.load():
    sys.exit("Modèle absent : lancer d'abord training/train.py")

print(f"{'cas':<22}{'score':>8}{'seuil':>8}  verdict")
for name, row in CASES.items():
    r = model_service.score(*row)
    print(f"{name:<22}{r['anomalyScore']:>8}{r['thresholdScore']:>8}  "
          f"{'OUTLIER' if r['outlier'] else 'normal'}")
