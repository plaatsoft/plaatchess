# PlaatChess

A Spring Boot and Thymeleaf browser chess game. Play as White against the computer, choose one of three computer levels, and follow the complete move list beside the board.

## Requirements

- Java 25 (Spring Boot 4.1 supports Java 17–27)
- Maven 3.9 or newer, or Gradle 9.1 or newer
- Network access to resolve dependencies from Maven Central and JitPack

## Run

```text
mvn spring-boot:run
```

Or run with Gradle:

```text
gradle bootRun
```

Open [http://localhost:9998](http://localhost:9998) in a browser.

## Package

Build an executable Spring Boot jar with Gradle:

```text
gradle bootJar
```

The jar is written to `build/libs/`.

## Test

```text
mvn test
```

Or run the tests with Gradle:

```text
gradle test
```

The chess service validates moves with Chesslib. The beginner opponent chooses a random legal move; the other levels use increasing minimax search depth.