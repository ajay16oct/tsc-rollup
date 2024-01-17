FROM adoptopenjdk/openjdk11:jdk-11.0.8_10-ubuntu
RUN apt-get update && apt-get install -y vim
RUN apt-get update && apt-get install -y less
RUN apt-get update && apt-get install -y telnet
RUN apt-get update && apt-get install -y curl
RUN apt-get update && apt-get install procps
RUN mkdir /var/tmp/rollup
RUN mkdir /var/tmp/rollup/files
ARG JAR_FILE=target/*.jar
COPY ${JAR_FILE} app.jar
ENTRYPOINT ["java","-Xmx512m","-jar","/app.jar"]
