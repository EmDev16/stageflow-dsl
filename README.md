# StageFlow

A JavaFX desktop app where you write **stage-blocking scripts** in a small language (DSL) and watch them play out live on a top-down stage view. The language is parsed with **ANTLR 4** – the new technology of this Short-Burst project.

This was a Java Advanced project made to learn and quickly understand new technologies.
```
ACTOR Romeo enters downstage_right in 3s;
ACTOR Juliet enters upstage_left in 2s;
Romeo moves to center in 2s;
Juliet looks at Romeo;
```

## Features

- Script editor with **live parsing** (300 ms after you stop typing, on a background thread)
- Top-down **stage canvas**: 9 acting areas, back/curtains on top, audience below
- **Play / Pause / Reset** animation
- **Syntax errors** (from ANTLR) and **scene errors** (e.g. moving an actor who hasn't entered), with line numbers; click an error to jump to the line
- **Save / load** scenes in an embedded H2 database (JDBC)
- Built-in examples, including the balcony scene from *Romeo and Juliet*

## Requirements

- JDK 21 (`JAVA_HOME` set, or run from IntelliJ's Maven tool window)
- Maven (the wrapper `mvnw` is included)

## How to run

```bash
./mvnw clean javafx:run
```

Run the tests:

```bash
./mvnw test
```

In IntelliJ: run `mvn compile` once, then *Reload All Maven Projects*, so the ANTLR-generated classes are found.

## Documentation

- `docs/dsl.md` – the language: commands, stage, timing, errors, examples
- `docs/learning-log.md` – how I learned ANTLR, step by step
- `examples/` – example scripts (`.stage`)

## Design in one line

`text → ANTLR lexer → tokens → ANTLR parser → parse tree → visitor → List<Command> → TimelineBuilder → Timeline → canvas`

## Known limitations

- Commands run one after another; no simultaneous moves yet
- No `exits` and no lights yet; only a rectangular stage
- No time slider (play / pause / reset only)

## Use of AI

An AI assistant was used in this project: to coach me while learning ANTLR, to review my grammar attempts, to write down some language design and a lot of the Java application code. I studied that code with the explanation file. The language design decisions, the learning log, the Hello grammar and my grammar attempts are my own work (Everything ANTLR related).

## Libraries and licenses

| Library | Use | License |
|---|---|---|
| ANTLR 4.13.2 | parser generator + runtime | BSD 3-Clause |
| OpenJFX 21 | user interface | GPL v2 + Classpath Exception |
| H2 2.2.224 | embedded database | MPL 2.0 / EPL 1.0 |
| JUnit 5.10 | tests | EPL 2.0 |
