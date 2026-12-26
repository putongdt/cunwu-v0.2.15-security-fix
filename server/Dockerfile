# 构建镜像（需先在本机执行 gradle bootJar）
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY build/libs/*.jar /app/app.jar
ENV TZ=Asia/Shanghai
EXPOSE 8080
ENTRYPOINT ["java", "-Xms256m", "-Xmx1024m", "-jar", "/app/app.jar"]
