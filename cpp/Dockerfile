FROM ubuntu:24.04

RUN apt-get update && apt-get install -y --no-install-recommends gcc libc6-dev openjdk-21-jdk-headless && rm -rf /var/lib/apt/lists/*

WORKDIR /cpp

CMD ./gradlew assemble
