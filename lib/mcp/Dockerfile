# build first: ./gradlew :lib:mcp:installDist
# then from the repository root: docker build -f lib/mcp/Dockerfile .
FROM eclipse-temurin:21-jre
LABEL io.modelcontextprotocol.server.name="io.github.krossovochkin/chesskt"
LABEL org.opencontainers.image.source="https://github.com/krossovochkin/chess.kt"
COPY lib/mcp/build/install/mcp /app
ENTRYPOINT ["/app/bin/mcp"]
