#!/bin/bash

# Prompt for ports with default fallbacks
read -p "Enter server port [default: 8081]: " SERVER_PORT
SERVER_PORT=${SERVER_PORT:-8081}

read -p "Enter LAN transfer TCP port [default: 9091]: " TCP_PORT
TCP_PORT=${TCP_PORT:-9091}

# Validate that inputs are numbers
if ! [[ "$SERVER_PORT" =~ ^[0-9]+$ ]] || ! [[ "$TCP_PORT" =~ ^[0-9]+$ ]]; then
  echo "Error: Both ports must be valid numbers."
  exit 1
fi

echo "Starting server on port $SERVER_PORT (TCP port: $TCP_PORT)..."

./mvnw spring-boot:run \
  -Dspring-boot.run.arguments="--server.port=$SERVER_PORT --lan.transfer.tcp-port=$TCP_PORT"
