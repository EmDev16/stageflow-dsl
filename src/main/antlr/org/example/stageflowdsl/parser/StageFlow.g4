grammar StageFlow;

// ===== Parser rules (lowercase) =====
// A script is an optional STAGE line, then any number of commands, then the end of the file.
script      : stageDecl? command* EOF ;
stageDecl   : STAGE NUMBER X NUMBER SEMI ;                  // STAGE 10 x 6;

command     : enterCmd
            | moveCmd
            | waitCmd
            | turnCmd
            | lookCmd
            | sitCmd
            | standCmd
            | stepBackCmd
            | feelCmd
            ;

// --- Must (v1 core) ---
enterCmd    : ACTOR ID ENTERS ID (IN DURATION)? SEMI ;      // ACTOR Sam enters stage_left;  /  ... in 2s;
moveCmd     : ID MOVES TO ID IN DURATION SEMI ;             // Sam moves to center in 2.0s;
waitCmd     : WAIT DURATION SEMI ;                          // wait 1.5s;

// --- Should / Could ---
turnCmd     : ID TURNS TO ID SEMI ;                         // Sam turns to audience;
lookCmd     : ID LOOKS AT ID SEMI ;                         // Sam looks at Anna;  /  Sam looks at center;
sitCmd      : ID SITS SEMI ;                                // Sam sits;
standCmd    : ID STANDS SEMI ;                              // Sam stands;
stepBackCmd : ID STEPS BACK SEMI ;                          // Sam steps back;
feelCmd     : ID FEELS ID SEMI ;                            // Sam feels nervous;

// ===== Lexer rules (UPPERCASE) =====
// 1. Keywords FIRST: when two rules match the same text, the rule defined first wins.
ACTOR  : 'ACTOR' ;
STAGE  : 'STAGE' ;
ENTERS : 'enters' ;
MOVES  : 'moves' ;
TO     : 'to' ;
IN     : 'in' ;
WAIT   : 'wait' ;
X      : 'x' ;
TURNS  : 'turns' ;
LOOKS  : 'looks' ;
AT     : 'at' ;
SITS   : 'sits' ;
STANDS : 'stands' ;
STEPS  : 'steps' ;
BACK   : 'back' ;
FEELS  : 'feels' ;

// 2. Values
DURATION : DIGITS ('.' DIGITS)? [sm] ;      // 2s, 2.0s, 1m, 1.5m  (longest match beats NUMBER)
NUMBER   : DIGITS ;                          // 10, 6 (stage size)
ID       : [a-zA-Z] [a-zA-Z0-9_]* ;          // Sam, Actor_b1, ACTOR_T2, center
SEMI     : ';' ;
fragment DIGITS : [0-9]+ ;

// 3. Things to skip
COMMENT  : '//' ~[\r\n]* -> skip ;           // everything until the end of the line
WS       : [ \t\r\n]+ -> skip ;
