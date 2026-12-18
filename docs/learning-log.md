# StageFlow – Learning log (ANTLR 4)

How I learned ANTLR 4 for the Short-Burst project. One entry per study session: date, source, what I did, what I learned, what went wrong.

## Sources

| Date | Source | Link | What I learned |
|---|---|---|---|
| | ANTLR official site / docs | https://www.antlr.org | |
| | ANTLR 4 getting started (GitHub docs) | https://github.com/antlr/antlr4/blob/master/doc/getting-started.md | |
| 2026-12-14 | Google search + AI | Finding how to set up ANTLR in IntelliJ and test a first grammar | Ran and tested the grammar myself in ANTLR Preview; found the plugin conflict myself |

## Session log

### 2026-12-14 – Project setup problems (git, JAVA_HOME, IntelliJ crash)
- **Goal:** Get the project building with Maven and pushed to GitHub.
- **What I did (commands, files):** Ran `git init`, committed and pushed to https://github.com/EmDev16/stageflow-dsl. Set `JAVA_HOME` to IntelliJ's JDK (`.jdks\openjdk-21.0.2`) so `./mvnw clean compile` works. Configured the ANTLR Maven plugin to read grammars from `src/main/antlr` and generate a visitor. Added `gen/` to `.gitignore`.
- **What went wrong and how I fixed it:** `mvnw` failed with "JAVA_HOME not found" (fixed by setting JAVA_HOME). The folder was not a git repo yet (fixed with `git init` + remote). IntelliJ crashed on startup because of conflicting ANTLR plugins (see surprise #2).
- **What I learned:** Maven needs JAVA_HOME even if IntelliJ has a JDK; the ANTLR Maven plugin looks in `src/main/antlr4` by default; IDE problems can be diagnosed from `idea.log`.

### 2026-12-14 – First tiny grammar (Hello.g4)
- **Goal:** Build and test a minimal ANTLR grammar before starting the StageFlow grammar.
- **What I did (commands, files):** Searched on Google how to start with ANTLR in IntelliJ and followed the steps. Installed the ANTLR plugin in IntelliJ. Created `src/main/antlr/Hello.g4` with a `greet` rule. Tested the rule in the ANTLR Preview window.
- **What went wrong and how I fixed it:** Testing the rule did not work at first. The cause was that I had also installed "ANTLR Plus" (the plugin with the purple icon), which immediately binds the grammar rules and got in the way. I tested in ANTLR Preview instead, and there it worked.
- **What I learned:** Two plugins for the same language can conflict in IntelliJ; ANTLR Preview is the place to quickly test a rule against input.

## Tiny tutorial grammar (Step 2)
- **Grammar I built (e.g. `hello NAME`):**

```antlr
grammar Hello;
greet : 'hello' ID ;
ID : [a-zA-Z]+ ;
WS : [ \t\r\n]+ -> skip ;
```
- **How I generated and ran the lexer/parser:** Tested with the IntelliJ ANTLR plugin's ANTLR Preview (right-click the `greet` rule → Test Rule, then type input).
- **Parse tree screenshot or description (IntelliJ ANTLR plugin / `TestRig -gui`):**
- **Test inputs and results (2026-12-15):**

| Input | Result | My explanation |
|---|---|---|
| `hello Sam` | Works | Matches `'hello'` followed by an `ID` |
| `hello Sam2` | Error: the `2` is not recognized | `ID` only allows letters, so the lexer has no rule for `2` |
| `hello` | Error: `ID` missing | The `greet` rule needs a name after `hello` |
| `Hello Sam` | Error | The greet rule says `'hello'` in lowercase, so `Hello` does not match it |

What I noticed: the rules have to be very specific. ANTLR only accepts exactly what the grammar describes.

## In my own words
- **Lexer rules vs parser rules:** The lexer decides what the words are (tokens), the parser decides if they are in the right order. `hello Sam2` failed in the lexer (no rule for `2`), `Hello Sam` and `hello` failed in the parser.


## StageFlow grammar – attempt 1 (2026-12-16, without hints, 2 Google searches)

```antlr
grammar StageFlow;
script     : stageDecl? command* EOF ;
stageDecl  : NUMBER STAGE NUMBER ;
command    : enterCmd | moveCmd | waitCmd ;
enterCmd   : ACTOR ID STAGE DURATION SEMI ;
moveCmd    : ACTOR ID MOVES TO ID STAGE DURATION ;
waitCmd    : STAGE WAIT PLUS DURATION ;
ACTOR : 'ACTOR' ;
STAGE : "ENTERS", "MOVES", "TO", "IN", "WAIT", "X" ;
DURATION : MINUTES | SECONDS ;
fragment MINUTES : [0-9] ;
fragment SECONDS : [0-9] ;
NUMBER   : [1-40] ;
ID       : [a-zA-Z]+ | [0-9] ;
SEMI     : ';' ;
COMMENT  : '//' -> skip ;
WS       : [ \t\r\n]+ -> skip ;
```

What was right: the structure (parser rules lowercase, lexer rules uppercase), `script` with `stageDecl?`, `command*` and `EOF`, `command` as alternatives, `SEMI`, `WS -> skip`, and using `fragment`.

What was wrong (from the review): all keywords in one token (and with double quotes and commas); keywords in capitals while my DSL uses lowercase; wrong word order in `stageDecl` and missing `;`; `enterCmd`/`moveCmd`/`waitCmd` did not follow my syntax; `[1-40]` is a set of characters, not a number range; the duration had no unit; `COMMENT` only skipped the two slashes.

Attempt 2 (typed by me after the review): `docs/learning/StageFlow-attempt2-mine.g4`. It still had two typos (`[a-zA-A0-9_]` and the COMMENT rule) which were fixed in the final grammar.

**My answers to the review questions:**
1. *Why does `2s` become a DURATION and not NUMBER + ID?* Using DURATION makes it easier to write times like `1.5s`. (Correction: the reason is that ANTLR's lexer always takes the longest match – DURATION matches `2s`, NUMBER only `2`.)
2. *Why can't an actor be called `x`?* Because `x` is already a keyword with its own token.

**What I learned:** you need to be very intentional in your parser rules when using the lexer, which I didn't always do if you compare. Every word has its own token. Optional is between brackets.

## 3 things that surprised me or went wrong (video material)
1. ANTLR Plus and the ANTLR plugin conflicted: testing a rule did not work until I used ANTLR Preview.
2. IntelliJ would not start anymore (internal error). I had installed three ANTLR plugins (ANTLR v4, ANTLR4 Helper, ANTLR v4 Grammar). In `idea.log` I found the cause: `ImplementationConflictException: Language with ID 'ANTLRv4' is already registered`, because two plugins registered the same language. IntelliJ also kept running in the background, so clicking it again did nothing. Fix: disabled the extra plugins via `disabled_plugins.txt`, killed the stuck `idea64` process, and kept only the official ANTLR v4 plugin. Lesson: install one plugin per tool, and check the IDE log when something fails.
3. The rules need to be very specific: only `hello Sam` worked; `hello Sam2`, `hello` and `Hello Sam` all gave errors.

## AI use
| Date | Tool | What I used it for | What I checked or changed myself |
|---|---|---|---|
| 2026-12-14 | Google search + AI | Finding how to set up ANTLR in IntelliJ and test a first grammar | Ran and tested the grammar myself in ANTLR Preview; found the plugin conflict myself |
| 2026-12-16 | Claude | Review of my grammar attempt 1: explanation of each mistake and a corrected version | Typed the corrected grammar myself; answered the review questions |
| 2026-12-17 | Claude | Because of the deadline: wrote the Java application (visitor, timeline, JavaFX UI, thread pool, JDBC, tests), extended the grammar with the Should/Could commands, and wrote docs/explanation.md | Studying the code with docs/explanation.md; running the app and the tests myself |
