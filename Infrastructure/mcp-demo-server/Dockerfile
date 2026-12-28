FROM python:3.12-slim
WORKDIR /app
COPY mcp_demo_server.py .
USER 10001
EXPOSE 8094
CMD ["python", "-u", "mcp_demo_server.py", "8094"]
