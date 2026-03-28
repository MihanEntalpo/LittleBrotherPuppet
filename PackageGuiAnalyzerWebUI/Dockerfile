FROM python:3.12-slim

WORKDIR /app

COPY pyproject.toml README.md SPEC.md ./
COPY package_gui_analyzer_webui ./package_gui_analyzer_webui
COPY tests ./tests
COPY config.example.yaml ./config.example.yaml

RUN pip install --no-cache-dir .

EXPOSE 8181

CMD ["python", "-m", "package_gui_analyzer_webui.main", "--config", "/app/config.yaml"]
