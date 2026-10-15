#!/bin/bash
echo "Waiting for Ollama to start..."
until curl -sf http://localhost:11434/api/tags > /dev/null 2>&1; do
  sleep 2
done
echo "Pulling model qwen2.5:3b..."
curl -sf http://localhost:11434/api/pull -d '{"name":"qwen2.5:3b"}' | tail -1
echo "Ollama ready with qwen2.5:3b"
