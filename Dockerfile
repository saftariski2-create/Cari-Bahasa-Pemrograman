# Build stage
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY src/ src/
RUN mkdir -p out && javac -encoding UTF-8 -d out src/caribahasa/*.java

# Run stage
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/out/ out/
COPY public/ public/
COPY data/ data/
ENV PORT=3000
EXPOSE 3000
CMD ["java", "-cp", "out", "caribahasa.Server"]
