FROM python:3.11-slim

ENV PYTHONDONTWRITEBYTECODE=1
ENV PYTHONUNBUFFERED=1
ENV PIP_DISABLE_PIP_VERSION_CHECK=1
ENV PIP_NO_CACHE_DIR=1
ENV PIP_DEFAULT_TIMEOUT=120
ENV PIP_RETRIES=8

ENV HF_HOME=/data/hf-cache
ENV TRANSFORMERS_CACHE=/data/hf-cache

WORKDIR /app

# 生产 Compose 将宿主机 MySQL Unix socket 绑定到这个文件。
# 预先创建同类型目标，避免 runc 把缺失路径当目录创建后出现
# "not a directory / file onto directory" 挂载失败。
RUN mkdir -p /run/mysqld \
  && touch /run/mysqld/mysqld.sock \
  && chmod 0777 /run/mysqld \
  && chmod 0666 /run/mysqld/mysqld.sock

RUN apt-get update \
  && apt-get install -y --no-install-recommends \
    ca-certificates \
    curl \
  && rm -rf /var/lib/apt/lists/*

COPY requirements.txt /app/requirements.txt

RUN python -m pip install --upgrade pip \
  && python -m pip install --index-url https://download.pytorch.org/whl/cpu torch==2.2.2 torchvision==0.17.2 \
  && python -m pip install -r /app/requirements.txt

COPY app /app/app

EXPOSE 8000

CMD ["python", "-m", "app.main"]
