# StageFlow DSL – Language design (v1)

StageFlow scripts describe stage blocking: who enters, where actors move, how they face, and how long things take. This document lists every command and every design decision, with the reason behind it.

Script files use the extension **`.stage`**.

---

## 1. The stage

### Top-down view

The stage is drawn from above, like a director's floor plan. The **back of the stage (curtains, upstage) is at the top**, the **audience is at the bottom**.

```
            BACK (curtains)  –  UPSTAGE
   (0,0) ┌───────────────┬───────────────┬───────────────┐
         │ upstage_right │    upstage    │ upstage_left  │
         ├───────────────┼───────────────┼───────────────┤
         │  stage_right  │    center     │  stage_left   │
         ├───────────────┼───────────────┼───────────────┤
         │downstage_right│   downstage   │downstage_left │
         └───────────────┴───────────────┴───────────────┘ (width, depth)
              DOWNSTAGE  –  AUDIENCE  (they look "up" at the stage)
```

- **Stage left / stage right are seen from the actor**, who faces the audience (theater convention). So `stage_left` is on the **audience's right**, and on the right side of the picture. When we see an actor go to their left, it is the audience's right.
- **(0,0)** is the top-left corner of the picture: upstage (at the back, by the curtains), on the audience's left = the actor's right.
- x goes from left to right in the picture (0 → width), y goes from the back to the audience (0 → depth).
- **Units are metres.**

### Stage size

- Default size: **10 m wide × 6 m deep**.
- The size can be changed with an optional first line: `STAGE 12 x 8;`
  *Why:* real stages differ in proportions, so the size should not be fixed.

### Named positions

The stage is split into the classic **9 acting areas** (3 columns × 3 rows). This also answers "halfway" spots: `upstage_left` lies between `upstage` and `stage_left`.

Positions are defined **as a percentage of the stage size**, so they stay correct when the stage size changes.

| Column (x) | % of width | Row (y) | % of depth |
|---|---|---|---|
| `*_right` (audience's left) | 15 % | `upstage*` | 20 % |
| center column | 50 % | middle row | 50 % |
| `*_left` (audience's right) | 85 % | `downstage*` | 80 % |

On the default 10 × 6 stage that gives:

| Position | x | y |
|---|---|---|
| `upstage_right` | 1.5 | 1.2 |
| `upstage` | 5.0 | 1.2 |
| `upstage_left` | 8.5 | 1.2 |
| `stage_right` | 1.5 | 3.0 |
| `center` | 5.0 | 3.0 |
| `stage_left` | 8.5 | 3.0 |
| `downstage_right` | 1.5 | 4.8 |
| `downstage` | 5.0 | 4.8 |
| `downstage_left` | 8.5 | 4.8 |

*Why named positions only (no raw coordinates like `(3,2)`) in v1:* names are what directors and actors actually use, and they are easier to read for everyone.

---

## 2. Commands

Every command ends with `;`. Keywords are case-sensitive: `ACTOR` and `STAGE` in capitals, everything else lowercase.

| Command | Syntax | Takes time? | Priority |
|---|---|---|---|
| Stage size | `STAGE 12 x 8;` | – | Must |
| Enter | `ACTOR Sam enters stage_left;` | Instant | Must |
| Enter (walking on) | `ACTOR Sam enters stage_left in 2s;` | Yes | Must |
| Move | `Sam moves to center in 2.0s;` | Yes | Must |
| Wait | `wait 1.5s;` | Yes | Must |
| Comment | `// text until end of line` | – | Must |
| Turn | `Sam turns to audience;` (also `upstage`, `stage_left`, `stage_right`) | Instant | Should |
| Look at | `Sam looks at Anna;` or `Sam looks at center;` | Instant | Should |
| Sit / stand | `Sam sits;` · `Sam stands;` | Instant | Should |
| Step back | `Sam steps back;` (1 m, away from where Sam faces, takes 1 s) | Yes | Could |
| Emotion | `Sam feels nervous;` (shown as a label next to the actor) | Instant | Could |

Priority: **Must** = v1 core, **Should** = add if the core works, **Could** = only with time left. Everything else is future work (see section 6).

### Details per command

- **Enter.** Without `in`, the actor appears at the position instantly. With `in`, the actor walks on from the nearest wing (side of the stage) and arrives after that time; actors entering a center-column position come from the `stage_left` wing.
  *Why:* sometimes an entrance takes time, sometimes an actor is simply "there" when the lights come up.
- **Facing.** An actor who enters faces the audience. `turns` and `looks at` change where they face. The canvas shows this with a small arrow.
- **Sitting.** `Sam stands;` is needed so a sitting actor can stand up again.
- **Emotion.** The word after `feels` is free text (one word).

### Names

- An actor name starts with a letter, followed by letters, digits or `_`. Examples: `Sam`, `Actor_b1` (first background actor), `ACTOR_T2` (second tree actor).
- Names are case-sensitive: `Sam` and `sam` are two different actors.
- Keywords cannot be used as names.

### Durations

- Seconds: `2s` or `2.0s`. Minutes for longer cases: `1m` or `1.5m`.
- The unit is always required, so you are always specific.
- A duration must be greater than 0.

### Layout

- Whitespace and line breaks do not matter. Several commands may be written on one line.
- Only `//` line comments.

---

## 3. Timing

- Commands run **one after another**: each command starts when the previous one ends.
- `wait` adds a pause.
- Instant commands (enter without `in`, turns, looks at, sits, stands, feels) take 0 seconds.
- **No simultaneous moves in v1** (two actors moving at the same moment). Planned for a later version.

*Why:* sequential timing is easy to read and easy to compute. Simultaneous movement needs extra syntax and is a good next step.

---

## 4. Errors

### Syntax errors (caught by ANTLR, from the grammar)

- Missing `;`
- Unknown keyword or wrong word order (e.g. `Sam move to center`)
- Bad duration (e.g. `2.0` without a unit, `2h`)
- Bad stage size (e.g. `STAGE 12;`)

### Semantic errors (checked by my own code after parsing)

- Unknown position (e.g. `centre`). *Why semantic:* the grammar accepts any name as a position, so I can give a clear message: "Unknown position 'centre' on line 3".
- Move, turn, look, sit, step or feel for an actor who has not entered yet.
- An actor entering twice.
- `looks at` an actor who is not on stage.
- Moving or stepping back while sitting (the actor must stand first).
- `steps back` that would leave the stage.
- A duration of 0.
- `STAGE` that is not the first command, or a size of 0.

*Why these checks:* the program always knows where every actor is, what they face and whether they sit, so it can catch mistakes a director would also notice.

### Allowed (no error)

- Moving to the position the actor is already on (nothing happens).
- Two actors on the same position (they can stand next to each other).

---

## 5. Example scripts

### Short (`examples/short.stage`)

```
ACTOR Sam enters stage_left;
Sam moves to center in 2s;
```

### Normal (`examples/normal.stage`)

```
// Scene 1: the meeting
STAGE 10 x 6;

ACTOR Anna enters stage_right in 2s;
ACTOR Sam enters upstage_left;
wait 1s;
Sam moves to center in 3.0s;
Anna looks at Sam;
Sam turns to audience;
Sam sits;
wait 2s;
Anna feels nervous;
Anna steps back;
```

### Real scene (`examples/balcony.stage`)

A simplified blocking of the balcony scene from *Romeo and Juliet* (Act 2, Scene 2), to show the language works for a real, well-known scene. Only movement and focus are written; the dialogue stays in the script of the play.

```
// Juliet's balcony is upstage left; Romeo is in the garden below.
STAGE 10 x 6;

ACTOR Romeo enters downstage_right in 3s;
Romeo looks at upstage_left;
wait 2s;
ACTOR Juliet enters upstage_left in 2s;
Juliet turns to audience;
wait 3s;
Romeo moves to stage_right in 2s;
Romeo feels nervous;
Juliet looks at upstage;
wait 4s;
Romeo moves to center in 2s;
Juliet looks at Romeo;
Romeo looks at Juliet;
Juliet feels surprised;
wait 3s;
Romeo moves to upstage in 3s;
Juliet looks at Romeo;
```

### Broken (`examples/broken.stage`) – for tests and the demo

```
ACTOR Sam enters stage_left;
Sam moves to centre in 2s;
Tom moves to center in 1s;
ACTOR Sam enters center;
Sam sits;
Sam moves to upstage in 2s;
Sam moves to center in 2.0
```

Expected errors:

| Line | Type | Message |
|---|---|---|
| 2 | Semantic | Unknown position 'centre' |
| 3 | Semantic | Actor 'Tom' has not entered |
| 4 | Semantic | Actor 'Sam' has already entered |
| 6 | Semantic | 'Sam' is sitting; add 'Sam stands;' first |
| 7 | Syntax | Duration needs a unit (s or m), and missing ';' |

---

## 6. Future work (not in v1)

- `exits` (leave the stage)
- Lights (`LIGHTS spotlight Sam;`)
- Simultaneous moves
- Raw coordinates (`moves to (3, 2)`) and positions like "between center and stage_left"
- Case-insensitive keywords
- Stage shapes: `STAGE thrust 12 x 8;`, `STAGE horseshoe 12 x 8;`, `STAGE arena 12 x 8;`. v1 only has the classic rectangular (proscenium) stage. The `STAGE` command was kept so a shape word can be added before the size later without breaking existing scripts.
