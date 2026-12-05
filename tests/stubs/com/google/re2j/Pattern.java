package com.google.re2j;
/** Compile-only desktop test double. These tests do not validate RE2 semantics. */
public final class Pattern {
    private final java.util.regex.Pattern delegate;
    private Pattern(java.util.regex.Pattern p){delegate=p;}
    public static Pattern compile(String text){
        try{return new Pattern(java.util.regex.Pattern.compile(text));}
        catch(java.util.regex.PatternSyntaxException e){throw new PatternSyntaxException();}
    }
    public java.util.regex.Matcher matcher(CharSequence s){return delegate.matcher(s);}
}
