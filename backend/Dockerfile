FROM maven:3.10-eclipse-temurin-25-noble

WORKDIR /app

COPY . /app

RUN  useradd --system debi && mvn package

USER debi

EXPOSE 8080

CMD ["java", "-jar", "target/payroll-backend-1.0.jar"]