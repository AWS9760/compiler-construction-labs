package Lab8;

import java.util.*;

public class Task2_IdentifySymbols {

    static final String EPSILON = "ε";   // ε
    static final String END = "$";

    // ε is written as ε so the file compiles correctly on any system encoding
    static final String[] RULES = {
        "S  -> A S'",
        "S' -> - A S' | ε",
        "A  -> B A'",
        "A' -> / B A' | ε",
        "B  -> ( S ) | num"
    };

    static Map<String, List<List<String>>> grammar = new LinkedHashMap<>();
    static Set<String> nonTerminals = new LinkedHashSet<>();
    static Set<String> terminals = new LinkedHashSet<>();
    static String startSymbol;

    public static void main(String[] args) {
        useUtf8Output();
        storeGrammar(RULES);
        identifySymbols();

        printGrammar();
        printSymbols();
    }

    /** Print ε, ∩, ∅ correctly (on Windows cmd also run: chcp 65001) */
    static void useUtf8Output() {
        System.setOut(new java.io.PrintStream(
                new java.io.FileOutputStream(java.io.FileDescriptor.out), true,
                java.nio.charset.StandardCharsets.UTF_8));
    }

    /** Each rule "A -> x y | z" becomes grammar[A] = [[x, y], [z]] */
    static void storeGrammar(String[] rules) {
        for (String rule : rules) {
            String[] sides = rule.split("->");
            String lhs = sides[0].trim();
            for (String alternative : sides[1].split("\\|")) {
                List<String> rhs = new ArrayList<>(Arrays.asList(alternative.trim().split("\\s+")));
                if (rhs.size() == 1 && isEpsilon(rhs.get(0))) rhs = new ArrayList<>(List.of(EPSILON));
                List<List<String>> alts = grammar.computeIfAbsent(lhs, k -> new ArrayList<>());
                if (!alts.contains(rhs)) alts.add(rhs);         
            }
        }
    }

    static boolean isEpsilon(String s) {
        return s.equals(EPSILON) || s.equalsIgnoreCase("eps") || s.equalsIgnoreCase("epsilon") || s.equals("#");
    }

    static void printGrammar() {
        System.out.println("========== GRAMMAR ==========");
        for (String nt : grammar.keySet()) {
            List<String> alts = new ArrayList<>();
            for (List<String> p : grammar.get(nt)) alts.add(rhs(p));
            System.out.println(nt + " -> " + String.join(" | ", alts));
        }
    }

    static void identifySymbols() {
        nonTerminals.addAll(grammar.keySet());                
        startSymbol = grammar.keySet().iterator().next();     
        for (List<List<String>> productions : grammar.values())
            for (List<String> production : productions)
                for (String symbol : production)               
                    if (!nonTerminals.contains(symbol) && !symbol.equals(EPSILON))
                        terminals.add(symbol);
        terminals.add(END);
    }

    static void printSymbols() {
        System.out.println("\n========== SYMBOLS ==========");
        System.out.println("Non-terminals : " + fmt(nonTerminals));
        Set<String> t = new LinkedHashSet<>(terminals);
        t.remove(END);
        System.out.println("Terminals     : " + fmt(t) + "   (plus end marker $)");
        System.out.println("Start symbol  : " + startSymbol);
    }

    static String fmt(Collection<String> s) {
        return s.isEmpty() ? "∅" : "{ " + String.join(", ", s) + " }";
    }

    static String rhs(List<String> p) { return String.join(" ", p); }

    static String prod(String nt, List<String> p) { return nt + " -> " + rhs(p); }
}