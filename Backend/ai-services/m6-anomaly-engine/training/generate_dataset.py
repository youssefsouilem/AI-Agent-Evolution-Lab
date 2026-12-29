"""Génère un jeu SYNTHÉTIQUE d'exécutions normales (3 features)."""
import argparse
import numpy as np
import pandas as pd


def generate(n: int = 500, seed: int = 42) -> pd.DataFrame:
    rng = np.random.default_rng(seed)
    return pd.DataFrame({
        "durationMs": rng.normal(2500, 700, n).clip(500, 6000).astype(int),
        "tokensUsed": rng.normal(900, 250, n).clip(100, 2000).astype(int),
        "retryCount": rng.choice([0, 1, 2], n, p=[0.8, 0.15, 0.05]),
    })


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--rows", type=int, default=500)
    p.add_argument("--out", default="data/normal_executions.csv")
    a = p.parse_args()
    df = generate(a.rows)
    df.to_csv(a.out, index=False)
    print(f"{len(df)} lignes écrites dans {a.out}")
