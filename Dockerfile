# Stage 1: Build AgriCare WAR with Maven & JDK 17
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
COPY database ./database
RUN mvn -B -DskipTests package

# Stage 2: Apache Tomcat 10.1 Runtime + Pretrained PlantVillage ONNX Model
FROM tomcat:10.1-jdk17-temurin
RUN apt-get update && apt-get install -y --no-install-recommends curl ca-certificates \
    && rm -rf /var/lib/apt/lists/*

# Deploy as ROOT.war so AgriCare serves at "/"
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=build /app/target/agricare.war /usr/local/tomcat/webapps/ROOT.war

# Bundle model metadata and download the 9.2 MB MobileNetV2 ONNX weights
RUN mkdir -p /usr/local/tomcat/models /tmp/agricare-uploads
COPY models/config.json models/preprocessor_config.json models/README.md /usr/local/tomcat/models/
RUN curl -fsSL "https://huggingface.co/onnx-community/mobilenet_v2_1.0_224-plant-disease-identification-ONNX/resolve/main/onnx/model.onnx" \
    -o /usr/local/tomcat/models/plant_disease_mobilenetv2.onnx

COPY docker/entrypoint.sh /usr/local/tomcat/entrypoint.sh
RUN sed -i 's/\r$//' /usr/local/tomcat/entrypoint.sh && chmod +x /usr/local/tomcat/entrypoint.sh

ENV AGRICARE_MODEL_DIR=/usr/local/tomcat/models
ENV AGRICARE_UPLOAD_DIR=/tmp/agricare-uploads

EXPOSE 8080
CMD ["/usr/local/tomcat/entrypoint.sh"]
