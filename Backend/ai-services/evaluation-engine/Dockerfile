# Moteur d'evaluation de M4 (DeepEval) : meme methode que le moteur Optuna de M5.
FROM python:3.12-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
# DeepEval ecrit un petit dossier de travail : on l'envoie dans /tmp (utilisateur sans droits)
ENV HOME=/tmp DEEPEVAL_TELEMETRY_OPT_OUT=1
USER 10001
EXPOSE 8190
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8190"]
