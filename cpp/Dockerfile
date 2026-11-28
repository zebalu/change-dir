FROM ubuntu:latest

RUN apt update && apt install -y gcc openjdk-21-jdk

WORKDIR /cpp

CMD ./gradlew assemble
