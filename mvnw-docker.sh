#!/usr/bin/env sh
# Runs Maven inside the official image, so Java and Maven don't need to be installed.
# Usage: ./mvnw-docker.sh test   (extra args are passed to mvn)
set -eu
cd "$(dirname "$0")/server"
exec docker run --rm --network host -u "$(id -u):$(id -g)" \
  -v buzzline-m2:/var/maven/.m2 -e MAVEN_CONFIG=/var/maven/.m2 \
  -e DATABASE_URL -e DATABASE_USER -e DATABASE_PASSWORD \
  -v "$PWD":/app -w /app maven:3.9-eclipse-temurin-25 \
  mvn -B -Duser.home=/var/maven "$@"
