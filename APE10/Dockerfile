FROM eclipse-temurin:17-jdk

WORKDIR /app

COPY Practica_Bully/SimulacionBully.java ./Practica_Bully/SimulacionBully.java
RUN javac -d /app/clases Practica_Bully/SimulacionBully.java

CMD ["java", "-cp", "/app/clases", "SimulacionBully"]
