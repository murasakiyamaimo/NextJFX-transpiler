grammar Jsx;

element
    : '<' name=ID attribute* '>' content* '</' closeName=ID '>'
    | '<' name=ID attribute* '/>'
    ;

attribute
    : ID '=' STRING                        # AttrString
    | 'onClick=' '{' code=~[}]* '}'       # AttrCodeAction   // onClick={System.out.println(...)}
    | 'onClick=' name=STRING               # AttrMethodAction // onClick="view"
    ;

content
    : element
    | TEXT
    ;

ID     : [a-zA-Z_][a-zA-Z0-9_-]* ;
STRING : '"' (~["])* '"' ;
TEXT   : (~[<{}])+ ;
WS     : [ \t\r\n]+ -> skip ;