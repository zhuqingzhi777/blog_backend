# 多阶段构建：本机无需 JDK/Maven（NFR-07）；基础镜像经 docker.m.daocloud.io 加速站拉取
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY settings.xml /root/.m2/settings.xml
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /src/target/*.jar app.jar
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xmx512m -XX:MaxMetaspaceSize=192m -XX:+UseSerialGC"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
