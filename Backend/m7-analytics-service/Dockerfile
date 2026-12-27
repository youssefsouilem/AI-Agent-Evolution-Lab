FROM python:3.12-slim
WORKDIR /app
COPY requirements.lock.txt ./requirements.lock.txt
RUN pip install --no-cache-dir -r requirements.lock.txt
COPY app ./app
RUN useradd --create-home --uid 10001 appuser && mkdir /app/data && chown appuser:appuser /app/data
USER appuser
ENV APP_HOST=0.0.0.0
EXPOSE 8087
CMD ["python", "-m", "app.run"]
