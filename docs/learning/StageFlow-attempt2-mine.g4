grammar StageFlow;

// ===== Parser rules (lowercase) =====
script     : stageDecl? command* EOF ;
stageDecl  : STAGE NUMBER X NUMBER SEMI ;                 // STAGE 10 x 6;
command    : enterCmd | moveCmd | waitCmd ;
enterCmd   : ACTOR ID ENTERS ID (IN DURATION)? SEMI ;                 // ACTOR Sam enters stage_left;   and   ... in 2s;
moveCmd    : ID MOVES TO ID IN DURATION SEMI ;                 // Sam moves to center in 2.0s;
waitCmd    : WAIT DURATION SEMI ;                 // wait 1.5s;

// ===== Lexer rules (UPPERCASE) =====
// 1. Keywords FIRST
ACTOR : 'ACTOR' ;
STAGE : 'STAGE' ;
ENTERS : 'enters' ;
MOVES : 'moves' ;
TO : 'to' ;
IN : 'in' ;
WAIT : 'wait' ;
X : 'x' ;
// ... ENTERS, MOVES, TO, IN, WAIT, X ('x')03

// 2. Values
DURATION : DIGITS ('.'DIGITS)? [sm] ;                   // 2s, 2.0s, 1m, 1.5m
NUMBER   : DIGITS ;                   // 10 or 6 (stage size)
ID       : [a-zA-Z] [a-zA-A0-9_]* ;                   // Sam, Actor_b1, center
SEMI     : ';' ;
fragment DIGITS : [0-9]+ ;

// 3. Things to skip
COMMENT  : '//' -> skip ;
WS       : [ \t\r\n]+ -> skip ;