# 多阶段构建：先用 Maven+JDK25 编译打包，再用纯 JRE 运行，镜像更小更稳
FROM maven:3.9-eclipse-temurin-25 AS builder
WORKDIR /build
# 先只复制 pom 下载依赖，Docker 会缓存这一层，改代码不会重复下依赖
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
# 把打好的 fat jar 复制进运行镜像
COPY --from=builder /build/target/*.jar app.jar
EXPOSE 8080
# 按内存比例限制堆大小，2G 小机器也不会被拖垮
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60.0", "-jar", "app.jar"]